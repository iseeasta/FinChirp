-- FinChirp v2: profiles, username search, chat requests, several chats per person.
-- Only data the server must know lives here (profile, who chats with whom, messages).
-- Appearance, notification and layout settings stay on the phone.

-- ───────────── several chats per person; names now come from profiles ─────────────
drop index if exists public.room_members_one_room_per_user;
alter table public.room_members drop column if exists display_name;

drop function if exists public.create_room(text);
drop function if exists public.join_room(text, text);
drop function if exists public.leave_room();

-- ───────────────────────── tables ─────────────────────────

create table public.profiles (
  user_id      uuid primary key references auth.users(id) on delete cascade,
  username     text not null unique check (username ~ '^[a-z0-9_]{3,20}$'),
  display_name text not null check (char_length(display_name) between 1 and 30),
  avatar_emoji text not null default '🙂' check (char_length(avatar_emoji) between 1 and 16),
  avatar_color smallint not null default 0 check (avatar_color between 0 and 11),
  bio          text not null default '' check (char_length(bio) <= 140),
  discoverable boolean not null default true,
  created_at   timestamptz not null default now(),
  updated_at   timestamptz not null default now()
);

create table public.chat_requests (
  id           uuid primary key default gen_random_uuid(),
  from_user    uuid not null references auth.users(id) on delete cascade,
  to_user      uuid not null references auth.users(id) on delete cascade,
  status       text not null default 'pending' check (status in ('pending', 'accepted', 'declined')),
  room_id      uuid references public.rooms(id) on delete set null,
  created_at   timestamptz not null default now(),
  responded_at timestamptz,
  check (from_user <> to_user)
);
-- at most one pending request between two people, in either direction
create unique index chat_requests_one_pending
  on public.chat_requests (least(from_user, to_user), greatest(from_user, to_user))
  where status = 'pending';
create index chat_requests_to_idx on public.chat_requests (to_user, status);
create index chat_requests_from_idx on public.chat_requests (from_user, status);

create table public.blocks (
  blocker    uuid not null references auth.users(id) on delete cascade,
  blocked    uuid not null references auth.users(id) on delete cascade,
  created_at timestamptz not null default now(),
  primary key (blocker, blocked),
  check (blocker <> blocked)
);

create table public.rate_events (
  id         bigserial primary key,
  user_id    uuid not null,
  kind       text not null,
  created_at timestamptz not null default now()
);
create index rate_events_idx on public.rate_events (user_id, kind, created_at);

-- ───────────────────────── RLS ─────────────────────────

alter table public.profiles      enable row level security;
alter table public.chat_requests enable row level security;
alter table public.blocks        enable row level security;   -- no policies: RPC only
alter table public.rate_events   enable row level security;   -- no policies: RPC only

revoke all on public.profiles, public.chat_requests, public.blocks, public.rate_events from anon, authenticated;
revoke all on sequence public.rate_events_id_seq from anon, authenticated;
grant select on public.profiles, public.chat_requests to authenticated;

create or replace function public.shares_room_with(p_user uuid)
returns boolean
language sql stable security definer set search_path = public
as $$
  select exists (
    select 1
    from public.room_members a
    join public.room_members b on b.room_id = a.room_id
    where a.user_id = auth.uid() and b.user_id = p_user
  );
$$;

-- You can read your own profile and the profile of people you share a chat with.
-- Everyone else is only reachable through search_profiles().
create policy profiles_select on public.profiles
  for select to authenticated
  using (user_id = auth.uid() or public.shares_room_with(user_id));

-- Lets realtime deliver request events to the two people involved.
create policy requests_select on public.chat_requests
  for select to authenticated
  using (from_user = auth.uid() or to_user = auth.uid());

-- ───────────────────────── internal helpers ─────────────────────────

-- true = blocked (limit reached); false = allowed and the event is recorded.
create or replace function public._rate_limited(p_kind text, p_max int, p_window interval)
returns boolean
language plpgsql security definer set search_path = public
as $$
declare n int; uid uuid := auth.uid();
begin
  delete from rate_events where created_at < now() - interval '1 day';
  select count(*) into n from rate_events
   where user_id = uid and kind = p_kind and created_at > now() - p_window;
  if n >= p_max then return true; end if;
  insert into rate_events (user_id, kind) values (uid, p_kind);
  return false;
end $$;

create or replace function public._accept_request(p_req uuid, p_uid uuid)
returns uuid
language plpgsql security definer set search_path = public
as $$
declare r chat_requests%rowtype; rid uuid;
begin
  select * into r from chat_requests
   where id = p_req and to_user = p_uid and status = 'pending' for update;
  if not found then return null; end if;

  insert into rooms (code, code_expires_at, created_by) values (null, null, r.from_user)
  returning id into rid;
  insert into room_members (room_id, user_id) values (rid, r.from_user), (rid, r.to_user);
  update chat_requests set status = 'accepted', room_id = rid, responded_at = now() where id = r.id;
  return rid;
end $$;

-- ───────────────────────── profile ─────────────────────────

-- Create (first call) or update (later calls) my profile. The username is chosen once and then fixed.
create or replace function public.upsert_profile(
  p_username text, p_display_name text, p_emoji text, p_color int, p_bio text, p_discoverable boolean)
returns jsonb
language plpgsql security definer set search_path = public
as $$
declare
  uid uuid := auth.uid();
  u   text := lower(trim(both '@' from trim(coalesce(p_username, ''))));
begin
  if uid is null then raise exception 'not_authenticated'; end if;

  if exists (select 1 from profiles where user_id = uid) then
    update profiles
       set display_name = trim(p_display_name), avatar_emoji = p_emoji, avatar_color = p_color,
           bio = trim(coalesce(p_bio, '')), discoverable = p_discoverable, updated_at = now()
     where user_id = uid;
    return jsonb_build_object('ok', true);
  end if;

  if u !~ '^[a-z0-9_]{3,20}$' then
    return jsonb_build_object('ok', false, 'error', 'bad_username');
  end if;

  begin
    insert into profiles (user_id, username, display_name, avatar_emoji, avatar_color, bio, discoverable)
    values (uid, u, trim(p_display_name), p_emoji, p_color, trim(coalesce(p_bio, '')), p_discoverable);
  exception when unique_violation then
    return jsonb_build_object('ok', false, 'error', 'username_taken');
  end;
  return jsonb_build_object('ok', true);
end $$;

-- ───────────────────────── search + requests ─────────────────────────

-- Prefix search on username only (min 3 chars, max 10 results, rate limited) so the
-- directory can't be dumped. Hidden: non-discoverable people, people who blocked me, people I blocked.
create or replace function public.search_profiles(p_query text)
returns table (username text, display_name text, avatar_emoji text, avatar_color smallint, bio text, relation text)
language plpgsql security definer set search_path = public
as $$
declare
  uid uuid := auth.uid();
  q   text := lower(trim(both '@' from trim(coalesce(p_query, ''))));
begin
  if uid is null then raise exception 'not_authenticated'; end if;
  if not exists (select 1 from profiles me where me.user_id = uid) then raise exception 'need_profile'; end if;
  if char_length(q) < 3 then return; end if;
  if public._rate_limited('search', 30, interval '10 minutes') then raise exception 'rate_limited'; end if;

  return query
  select p.username, p.display_name, p.avatar_emoji, p.avatar_color, p.bio,
         case
           when exists (select 1 from room_members a join room_members b on b.room_id = a.room_id
                         where a.user_id = uid and b.user_id = p.user_id) then 'chatting'
           when exists (select 1 from chat_requests r
                         where r.status = 'pending' and r.from_user = uid and r.to_user = p.user_id) then 'requested'
           when exists (select 1 from chat_requests r
                         where r.status = 'pending' and r.to_user = uid and r.from_user = p.user_id) then 'incoming'
           else 'none'
         end
  from profiles p
  where p.discoverable
    and p.user_id <> uid
    and starts_with(p.username, q)
    and not exists (select 1 from blocks b where b.blocker = p.user_id and b.blocked = uid)
    and not exists (select 1 from blocks b where b.blocker = uid and b.blocked = p.user_id)
  order by p.username
  limit 10;
end $$;

-- Returns {ok:true,status:'pending'|'accepted',room_id?} or {ok:false,error:...}
create or replace function public.send_chat_request(p_username text)
returns jsonb
language plpgsql security definer set search_path = public
as $$
declare
  uid    uuid := auth.uid();
  u      text := lower(trim(both '@' from trim(coalesce(p_username, ''))));
  target uuid;
  disc   boolean;
  req    uuid;
  rid    uuid;
begin
  if uid is null then raise exception 'not_authenticated'; end if;
  if not exists (select 1 from profiles me where me.user_id = uid) then
    return jsonb_build_object('ok', false, 'error', 'need_profile');
  end if;
  if public._rate_limited('request', 10, interval '1 hour') then
    return jsonb_build_object('ok', false, 'error', 'rate_limited');
  end if;

  select p.user_id, p.discoverable into target, disc from profiles p where p.username = u;
  -- Same answer for "doesn't exist", "hidden" and "blocked you" so none of it can be probed.
  if target is null or target = uid or not disc
     or exists (select 1 from blocks b where b.blocker = target and b.blocked = uid) then
    return jsonb_build_object('ok', false, 'error', 'not_found');
  end if;
  if exists (select 1 from blocks b where b.blocker = uid and b.blocked = target) then
    return jsonb_build_object('ok', false, 'error', 'you_blocked_them');
  end if;
  if public.shares_room_with(target) then
    return jsonb_build_object('ok', false, 'error', 'already_chatting');
  end if;

  -- They already asked me: just say yes.
  select r.id into req from chat_requests r
   where r.status = 'pending' and r.from_user = target and r.to_user = uid;
  if found then
    rid := public._accept_request(req, uid);
    return jsonb_build_object('ok', true, 'status', 'accepted', 'room_id', rid);
  end if;

  if exists (select 1 from chat_requests r
              where r.status = 'pending' and r.from_user = uid and r.to_user = target) then
    return jsonb_build_object('ok', false, 'error', 'already_requested');
  end if;
  if exists (select 1 from chat_requests r
              where r.from_user = uid and r.to_user = target and r.status = 'declined'
                and r.responded_at > now() - interval '7 days') then
    return jsonb_build_object('ok', false, 'error', 'cooldown');
  end if;

  insert into chat_requests (from_user, to_user) values (uid, target);
  return jsonb_build_object('ok', true, 'status', 'pending');
end $$;

-- p_action: 'accept' | 'decline' | 'block'
create or replace function public.respond_chat_request(p_id uuid, p_action text)
returns jsonb
language plpgsql security definer set search_path = public
as $$
declare uid uuid := auth.uid(); rid uuid; sender uuid;
begin
  if uid is null then raise exception 'not_authenticated'; end if;

  if p_action = 'accept' then
    rid := public._accept_request(p_id, uid);
    if rid is null then return jsonb_build_object('ok', false, 'error', 'not_found'); end if;
    return jsonb_build_object('ok', true, 'room_id', rid);
  elsif p_action in ('decline', 'block') then
    update chat_requests set status = 'declined', responded_at = now()
     where id = p_id and to_user = uid and status = 'pending'
    returning from_user into sender;
    if not found then return jsonb_build_object('ok', false, 'error', 'not_found'); end if;
    if p_action = 'block' then
      insert into blocks (blocker, blocked) values (uid, sender) on conflict do nothing;
    end if;
    return jsonb_build_object('ok', true);
  end if;
  return jsonb_build_object('ok', false, 'error', 'bad_action');
end $$;

create or replace function public.cancel_chat_request(p_id uuid)
returns void
language sql security definer set search_path = public
as $$
  delete from chat_requests where id = p_id and from_user = auth.uid() and status = 'pending';
$$;

create or replace function public.list_chat_requests()
returns table (id uuid, direction text, username text, display_name text,
               avatar_emoji text, avatar_color smallint, bio text, created_at timestamptz)
language sql stable security definer set search_path = public
as $$
  select r.id,
         case when r.to_user = auth.uid() then 'incoming' else 'outgoing' end,
         p.username, p.display_name, p.avatar_emoji, p.avatar_color, p.bio, r.created_at
  from chat_requests r
  join profiles p on p.user_id = case when r.to_user = auth.uid() then r.from_user else r.to_user end
  where r.status = 'pending' and (r.to_user = auth.uid() or r.from_user = auth.uid())
  order by r.created_at desc;
$$;

create or replace function public.list_blocks()
returns table (username text, display_name text, avatar_emoji text, avatar_color smallint)
language sql stable security definer set search_path = public
as $$
  select p.username, p.display_name, p.avatar_emoji, p.avatar_color
  from blocks b join profiles p on p.user_id = b.blocked
  where b.blocker = auth.uid()
  order by b.created_at desc;
$$;

create or replace function public.unblock_user(p_username text)
returns void
language sql security definer set search_path = public
as $$
  delete from blocks
   where blocker = auth.uid()
     and blocked = (select p.user_id from profiles p
                     where p.username = lower(trim(both '@' from trim(coalesce(p_username, '')))));
$$;

-- ───────────────────────── chats (rooms) ─────────────────────────

-- Every chat I'm in, with the other person's profile (null while still waiting for an invite code to be used).
create or replace function public.list_chats()
returns table (room_id uuid, code text, code_expires_at timestamptz, partner_username text,
               partner_display_name text, partner_avatar_emoji text, partner_avatar_color smallint,
               partner_bio text, joined_at timestamptz)
language sql stable security definer set search_path = public
as $$
  select m.room_id, r.code, r.code_expires_at, p.username, p.display_name,
         p.avatar_emoji, p.avatar_color, p.bio, m.joined_at
  from room_members m
  join rooms r on r.id = m.room_id
  left join room_members o on o.room_id = m.room_id and o.user_id <> m.user_id
  left join profiles p on p.user_id = o.user_id
  where m.user_id = auth.uid()
  order by m.joined_at desc;
$$;

-- Invite-code route (for someone who isn't searchable). Returns {room_id, code}.
create or replace function public.create_room()
returns jsonb
language plpgsql security definer set search_path = public
as $$
declare uid uuid := auth.uid(); rid uuid; c text;
begin
  if uid is null then raise exception 'not_authenticated'; end if;
  if not exists (select 1 from profiles me where me.user_id = uid) then raise exception 'need_profile'; end if;

  delete from rooms where created_by = uid and code is not null and code_expires_at < now();
  if (select count(*) from rooms where created_by = uid and code is not null) >= 5 then
    raise exception 'too_many_open_codes';
  end if;

  loop
    c := public._new_code();
    exit when not exists (select 1 from rooms where code = c);
  end loop;

  insert into rooms (code, code_expires_at, created_by) values (c, now() + interval '24 hours', uid)
  returning id into rid;
  insert into room_members (room_id, user_id) values (rid, uid);
  return jsonb_build_object('room_id', rid, 'code', c);
end $$;

-- {ok:true,room_id} or {ok:false,error:'invalid_code'|'rate_limited'|'room_full'|'own_code'|'need_profile'}
create or replace function public.join_room(p_code text)
returns jsonb
language plpgsql security definer set search_path = public
as $$
declare uid uuid := auth.uid(); r rooms%rowtype; n int;
begin
  if uid is null then raise exception 'not_authenticated'; end if;
  if not exists (select 1 from profiles me where me.user_id = uid) then
    return jsonb_build_object('ok', false, 'error', 'need_profile');
  end if;

  select count(*) into n from join_attempts
   where user_id = uid and created_at > now() - interval '10 minutes';
  if n >= 10 then return jsonb_build_object('ok', false, 'error', 'rate_limited'); end if;

  select * into r from rooms
   where code = upper(trim(p_code)) and code_expires_at > now() for update;
  if not found then
    insert into join_attempts (user_id) values (uid);
    return jsonb_build_object('ok', false, 'error', 'invalid_code');
  end if;

  if exists (select 1 from room_members m where m.room_id = r.id and m.user_id = uid) then
    return jsonb_build_object('ok', false, 'error', 'own_code');
  end if;
  select count(*) into n from room_members m where m.room_id = r.id;
  if n >= 2 then return jsonb_build_object('ok', false, 'error', 'room_full'); end if;

  insert into room_members (room_id, user_id) values (r.id, uid);
  update rooms set code = null, code_expires_at = null where id = r.id;
  return jsonb_build_object('ok', true, 'room_id', r.id);
end $$;

-- Ends one chat for both people (deletes the room and its messages).
create or replace function public.leave_room(p_room uuid)
returns void
language sql security definer set search_path = public
as $$
  delete from rooms where id = p_room and exists (
    select 1 from room_members m where m.room_id = p_room and m.user_id = auth.uid());
$$;

-- ───────────────────────── grants ─────────────────────────

revoke all on function
  public.shares_room_with(uuid), public._rate_limited(text, int, interval), public._accept_request(uuid, uuid),
  public.upsert_profile(text, text, text, int, text, boolean), public.search_profiles(text),
  public.send_chat_request(text), public.respond_chat_request(uuid, text), public.cancel_chat_request(uuid),
  public.list_chat_requests(), public.list_blocks(), public.unblock_user(text), public.list_chats(),
  public.create_room(), public.join_room(text), public.leave_room(uuid)
  from public, anon, authenticated;

grant execute on function
  public.shares_room_with(uuid),   -- used inside RLS policy evaluation
  public.upsert_profile(text, text, text, int, text, boolean), public.search_profiles(text),
  public.send_chat_request(text), public.respond_chat_request(uuid, text), public.cancel_chat_request(uuid),
  public.list_chat_requests(), public.list_blocks(), public.unblock_user(text), public.list_chats(),
  public.create_room(), public.join_room(text), public.leave_room(uuid)
  to authenticated;

alter publication supabase_realtime add table public.chat_requests;
