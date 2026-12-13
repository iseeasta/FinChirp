-- FinChirp: two-person text chat. Server is the source of truth.
-- Run in Supabase SQL editor (or `supabase db push`).
-- Enable "Anonymous sign-ins" under Authentication > Providers first.

create extension if not exists pgcrypto;

-- ───────────────────────── tables ─────────────────────────

create table public.rooms (
  id          uuid primary key default gen_random_uuid(),
  code        text unique,                 -- null once the room is full
  code_expires_at timestamptz,
  created_by  uuid not null references auth.users(id) on delete cascade,
  created_at  timestamptz not null default now()
);

create table public.room_members (
  room_id      uuid not null references public.rooms(id) on delete cascade,
  user_id      uuid not null references auth.users(id) on delete cascade,
  display_name text not null check (char_length(display_name) between 1 and 30),
  joined_at    timestamptz not null default now(),
  primary key (room_id, user_id)
);
-- a user can be in only one room at a time
create unique index room_members_one_room_per_user on public.room_members(user_id);

create table public.messages (
  id         uuid primary key,             -- generated on the client => idempotent retries
  room_id    uuid not null references public.rooms(id) on delete cascade,
  sender_id  uuid not null default auth.uid() references auth.users(id) on delete cascade,
  body       text not null check (char_length(body) between 1 and 2000),
  created_at timestamptz not null default now()
);
create index messages_room_created_idx on public.messages(room_id, created_at);

create table public.join_attempts (
  id         bigserial primary key,
  user_id    uuid not null,
  created_at timestamptz not null default now()
);
create index join_attempts_user_idx on public.join_attempts(user_id, created_at);

-- ───────────────────── helper (security definer avoids RLS recursion) ─────────────────────

create or replace function public.is_room_member(p_room uuid)
returns boolean
language sql stable security definer set search_path = public
as $$
  select exists (
    select 1 from public.room_members
    where room_id = p_room and user_id = auth.uid()
  );
$$;

-- ───────────────────────── RLS ─────────────────────────

alter table public.rooms         enable row level security;
alter table public.room_members  enable row level security;
alter table public.messages      enable row level security;
alter table public.join_attempts enable row level security;  -- no policies => no client access

revoke all on public.rooms, public.room_members, public.messages, public.join_attempts from anon, authenticated;
grant select on public.rooms, public.room_members, public.messages to authenticated;
grant insert on public.messages to authenticated;   -- only id, room_id, sender_id, body are meaningful; others default

create policy rooms_select on public.rooms
  for select to authenticated using (public.is_room_member(id));

create policy members_select on public.room_members
  for select to authenticated using (public.is_room_member(room_id));

create policy messages_select on public.messages
  for select to authenticated using (public.is_room_member(room_id));

create policy messages_insert on public.messages
  for insert to authenticated
  with check (sender_id = auth.uid() and public.is_room_member(room_id));

-- Clients must not be able to set created_at (server-controlled timestamp).
revoke insert on public.messages from authenticated;
grant insert (id, room_id, sender_id, body) on public.messages to authenticated;

-- ───────────────────────── RPCs ─────────────────────────

create or replace function public._new_code()
returns text language plpgsql
set search_path = public, extensions   -- Supabase installs pgcrypto in "extensions"
as $$
declare
  alphabet constant text := 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789'; -- no I, O, 0, 1
  bytes bytea := gen_random_bytes(8);
  out text := '';
begin
  for i in 0..7 loop
    out := out || substr(alphabet, (get_byte(bytes, i) % 32) + 1, 1);
  end loop;
  return out;
end $$;

-- Create a room and become its first member. Returns {room_id, code}.
create or replace function public.create_room(p_display_name text)
returns jsonb
language plpgsql security definer set search_path = public
as $$
declare
  uid uuid := auth.uid();
  rid uuid;
  c   text;
begin
  if uid is null then raise exception 'not_authenticated'; end if;
  if exists (select 1 from room_members where user_id = uid) then
    raise exception 'already_in_room';
  end if;

  loop
    c := public._new_code();
    exit when not exists (select 1 from rooms where code = c);
  end loop;

  insert into rooms (code, code_expires_at, created_by)
  values (c, now() + interval '24 hours', uid)
  returning id into rid;

  insert into room_members (room_id, user_id, display_name)
  values (rid, uid, trim(p_display_name));

  return jsonb_build_object('room_id', rid, 'code', c);
end $$;

-- Join with a code. Failures are returned (not raised) so attempts are logged.
-- Returns {ok:true, room_id} or {ok:false, error:'invalid_code'|'rate_limited'|'already_in_room'|'room_full'}.
create or replace function public.join_room(p_code text, p_display_name text)
returns jsonb
language plpgsql security definer set search_path = public
as $$
declare
  uid uuid := auth.uid();
  r   rooms%rowtype;
  n   int;
begin
  if uid is null then raise exception 'not_authenticated'; end if;

  -- rate limit: 10 failed attempts per 10 minutes
  select count(*) into n from join_attempts
   where user_id = uid and created_at > now() - interval '10 minutes';
  if n >= 10 then
    return jsonb_build_object('ok', false, 'error', 'rate_limited');
  end if;

  if exists (select 1 from room_members where user_id = uid) then
    return jsonb_build_object('ok', false, 'error', 'already_in_room');
  end if;

  -- lock the room row so two joiners can't both take the last seat
  select * into r from rooms
   where code = upper(trim(p_code)) and code_expires_at > now()
   for update;

  if not found then
    insert into join_attempts(user_id) values (uid);
    return jsonb_build_object('ok', false, 'error', 'invalid_code');
  end if;

  select count(*) into n from room_members where room_id = r.id;
  if n >= 2 then
    return jsonb_build_object('ok', false, 'error', 'room_full');
  end if;

  insert into room_members (room_id, user_id, display_name)
  values (r.id, uid, trim(p_display_name));

  -- single use: burn the code
  update rooms set code = null, code_expires_at = null where id = r.id;

  return jsonb_build_object('ok', true, 'room_id', r.id);
end $$;

-- Ends the chat for both people (deletes the room and its messages).
create or replace function public.leave_room()
returns void
language plpgsql security definer set search_path = public
as $$
declare rid uuid;
begin
  select room_id into rid from room_members where user_id = auth.uid();
  if rid is not null then
    delete from rooms where id = rid;   -- cascades to members and messages
  end if;
end $$;

revoke all on function public.create_room(text), public.join_room(text, text), public.leave_room(),
                       public._new_code(), public.is_room_member(uuid) from public, anon;
grant execute on function public.create_room(text), public.join_room(text, text), public.leave_room(),
                          public.is_room_member(uuid) to authenticated;
-- Supabase's default privileges grant execute to authenticated on new functions; the internal helper must not be callable.
revoke all on function public._new_code() from authenticated;

-- ───────────────────────── realtime ─────────────────────────
alter publication supabase_realtime add table public.messages;
alter publication supabase_realtime add table public.room_members;
alter publication supabase_realtime add table public.rooms;
