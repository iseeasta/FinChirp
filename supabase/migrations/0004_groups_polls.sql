-- FinChirp 0004: group chats, announcements (admin-only posts), polls.
-- Direct chats keep working unchanged (rooms.kind = 'direct').

-- ───────────────────────── schema ─────────────────────────

alter table public.rooms
  add column kind text not null default 'direct' check (kind in ('direct', 'group')),
  add column name text check (name is null or char_length(name) between 1 and 40),
  add column avatar_emoji text check (avatar_emoji is null or char_length(avatar_emoji) <= 8),
  add column avatar_color smallint check (avatar_color is null or avatar_color between 0 and 11);

alter table public.room_members
  add column role text not null default 'member' check (role in ('admin', 'member'));

alter table public.messages
  add column kind text not null default 'text' check (kind in ('text', 'announcement', 'poll'));

create table public.polls (
  id          uuid primary key default gen_random_uuid(),
  room_id     uuid not null references public.rooms(id) on delete cascade,
  message_id  uuid not null unique references public.messages(id) on delete cascade,
  question    text not null check (char_length(question) between 1 and 200),
  options     text[] not null check (array_length(options, 1) between 2 and 8),
  multi       boolean not null default false,
  closed      boolean not null default false,
  created_by  uuid not null references auth.users(id) on delete cascade,
  created_at  timestamptz not null default now()
);
create index polls_room_idx on public.polls(room_id);

create table public.poll_votes (
  poll_id    uuid not null references public.polls(id) on delete cascade,
  room_id    uuid not null references public.rooms(id) on delete cascade,
  user_id    uuid not null references auth.users(id) on delete cascade,
  option_idx smallint not null check (option_idx between 0 and 7),
  primary key (poll_id, user_id, option_idx)
);

alter table public.polls      enable row level security;
alter table public.poll_votes enable row level security;

revoke all on public.polls, public.poll_votes from anon, authenticated;
grant select on public.polls, public.poll_votes to authenticated;  -- needed for realtime; writes only via RPC

create policy polls_select on public.polls
  for select to authenticated using (public.is_room_member(room_id));
create policy poll_votes_select on public.poll_votes
  for select to authenticated using (public.is_room_member(room_id));

-- ───────────────────────── helpers ─────────────────────────

create or replace function public._is_group_admin(p_room uuid)
returns boolean
language sql stable security definer set search_path = public
as $$
  select exists (
    select 1 from public.room_members m join public.rooms r on r.id = m.room_id
    where m.room_id = p_room and m.user_id = auth.uid() and m.role = 'admin' and r.kind = 'group'
  );
$$;

-- Only direct chats count as "already chatting" / contacts; group co-membership does not.
create or replace function public._has_direct_chat(p_a uuid, p_b uuid)
returns boolean
language sql stable security definer set search_path = public
as $$
  select exists (
    select 1 from public.room_members a
    join public.room_members b on b.room_id = a.room_id
    join public.rooms r on r.id = a.room_id
    where a.user_id = p_a and b.user_id = p_b and r.kind = 'direct'
  );
$$;

-- Clients may insert text, and admins may insert announcements in groups. Polls only via create_poll().
drop policy messages_insert on public.messages;
create policy messages_insert on public.messages
  for insert to authenticated
  with check (
    sender_id = auth.uid() and public.is_room_member(room_id)
    and (kind = 'text' or (kind = 'announcement' and public._is_group_admin(room_id)))
  );
revoke insert on public.messages from authenticated;
grant insert (id, room_id, sender_id, body, kind) on public.messages to authenticated;

-- ───────────────────────── direct-only fixes to 0003 ─────────────────────────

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
           when public._has_direct_chat(uid, p.user_id) then 'chatting'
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
  if target is null or target = uid or not disc
     or exists (select 1 from blocks b where b.blocker = target and b.blocked = uid) then
    return jsonb_build_object('ok', false, 'error', 'not_found');
  end if;
  if exists (select 1 from blocks b where b.blocker = uid and b.blocked = target) then
    return jsonb_build_object('ok', false, 'error', 'you_blocked_them');
  end if;
  if public._has_direct_chat(uid, target) then
    return jsonb_build_object('ok', false, 'error', 'already_chatting');
  end if;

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

-- ───────────────────────── chat list ─────────────────────────

drop function public.list_chats();
create function public.list_chats()
returns table (room_id uuid, kind text, name text, avatar_emoji text, avatar_color smallint, my_role text,
               member_count int, code text, code_expires_at timestamptz, partner_username text,
               partner_display_name text, partner_avatar_emoji text, partner_avatar_color smallint,
               partner_bio text, joined_at timestamptz)
language sql stable security definer set search_path = public
as $$
  select m.room_id, r.kind, r.name, r.avatar_emoji, r.avatar_color, m.role,
         (select count(*)::int from room_members x where x.room_id = m.room_id),
         r.code, r.code_expires_at, p.username, p.display_name, p.avatar_emoji, p.avatar_color, p.bio, m.joined_at
  from room_members m
  join rooms r on r.id = m.room_id
  left join room_members o on o.room_id = m.room_id and o.user_id <> m.user_id and r.kind = 'direct'
  left join profiles p on p.user_id = o.user_id
  where m.user_id = auth.uid()
  order by m.joined_at desc;
$$;

-- ───────────────────────── groups ─────────────────────────

create or replace function public.create_group(p_name text, p_emoji text, p_color int)
returns jsonb
language plpgsql security definer set search_path = public
as $$
declare uid uuid := auth.uid(); n text := trim(coalesce(p_name, '')); rid uuid;
begin
  if uid is null then raise exception 'not_authenticated'; end if;
  if not exists (select 1 from profiles me where me.user_id = uid) then
    return jsonb_build_object('ok', false, 'error', 'need_profile');
  end if;
  if char_length(n) < 1 or char_length(n) > 40 then
    return jsonb_build_object('ok', false, 'error', 'bad_name');
  end if;
  if p_color is null or p_color < 0 or p_color > 11 then p_color := 0; end if;
  if (select count(*) from rooms where created_by = uid and kind = 'group') >= 20 then
    return jsonb_build_object('ok', false, 'error', 'too_many_groups');
  end if;
  if public._rate_limited('group', 10, interval '1 hour') then
    return jsonb_build_object('ok', false, 'error', 'rate_limited');
  end if;

  insert into rooms (kind, name, avatar_emoji, avatar_color, created_by)
  values ('group', n, left(coalesce(p_emoji, '👥'), 8), p_color, uid) returning id into rid;
  insert into room_members (room_id, user_id, role) values (rid, uid, 'admin');
  return jsonb_build_object('ok', true, 'room_id', rid);
end $$;

create or replace function public.update_group(p_room uuid, p_name text, p_emoji text, p_color int)
returns jsonb
language plpgsql security definer set search_path = public
as $$
declare n text := trim(coalesce(p_name, ''));
begin
  if not public._is_group_admin(p_room) then return jsonb_build_object('ok', false, 'error', 'not_admin'); end if;
  if char_length(n) < 1 or char_length(n) > 40 then return jsonb_build_object('ok', false, 'error', 'bad_name'); end if;
  if p_color is null or p_color < 0 or p_color > 11 then p_color := 0; end if;
  update rooms set name = n, avatar_emoji = left(coalesce(p_emoji, '👥'), 8), avatar_color = p_color where id = p_room;
  return jsonb_build_object('ok', true);
end $$;

-- People I already have a direct chat with (the only people I may add to a group).
create or replace function public.list_contacts()
returns table (username text, display_name text, avatar_emoji text, avatar_color smallint)
language sql stable security definer set search_path = public
as $$
  select distinct p.username, p.display_name, p.avatar_emoji, p.avatar_color
  from room_members a
  join rooms r on r.id = a.room_id and r.kind = 'direct'
  join room_members b on b.room_id = a.room_id and b.user_id <> a.user_id
  join profiles p on p.user_id = b.user_id
  where a.user_id = auth.uid()
  order by p.username;
$$;

create or replace function public.add_group_member(p_room uuid, p_username text)
returns jsonb
language plpgsql security definer set search_path = public
as $$
declare
  uid uuid := auth.uid();
  u text := lower(trim(both '@' from trim(coalesce(p_username, ''))));
  target uuid;
begin
  if not public._is_group_admin(p_room) then return jsonb_build_object('ok', false, 'error', 'not_admin'); end if;
  select p.user_id into target from profiles p where p.username = u;
  -- Same answer for unknown, not-a-contact and blocked, so this can't be used to probe people.
  if target is null or not public._has_direct_chat(uid, target)
     or exists (select 1 from blocks b where b.blocker = target and b.blocked = uid) then
    return jsonb_build_object('ok', false, 'error', 'not_contact');
  end if;
  if exists (select 1 from room_members m where m.room_id = p_room and m.user_id = target) then
    return jsonb_build_object('ok', false, 'error', 'already_member');
  end if;
  if (select count(*) from room_members m where m.room_id = p_room) >= 30 then
    return jsonb_build_object('ok', false, 'error', 'group_full');
  end if;
  insert into room_members (room_id, user_id, role) values (p_room, target, 'member');
  return jsonb_build_object('ok', true);
end $$;

create or replace function public.remove_group_member(p_room uuid, p_username text)
returns jsonb
language plpgsql security definer set search_path = public
as $$
declare target uuid;
begin
  if not public._is_group_admin(p_room) then return jsonb_build_object('ok', false, 'error', 'not_admin'); end if;
  select p.user_id into target from profiles p
   where p.username = lower(trim(both '@' from trim(coalesce(p_username, ''))));
  if target is null or target = auth.uid() then return jsonb_build_object('ok', false, 'error', 'not_found'); end if;
  delete from room_members where room_id = p_room and user_id = target;
  if not found then return jsonb_build_object('ok', false, 'error', 'not_found'); end if;
  return jsonb_build_object('ok', true);
end $$;

create or replace function public.set_member_role(p_room uuid, p_username text, p_role text)
returns jsonb
language plpgsql security definer set search_path = public
as $$
declare target uuid;
begin
  if p_role not in ('admin', 'member') then return jsonb_build_object('ok', false, 'error', 'bad_role'); end if;
  if not public._is_group_admin(p_room) then return jsonb_build_object('ok', false, 'error', 'not_admin'); end if;
  select p.user_id into target from profiles p
   where p.username = lower(trim(both '@' from trim(coalesce(p_username, ''))));
  if target is null or target = auth.uid() then return jsonb_build_object('ok', false, 'error', 'not_found'); end if;
  update room_members set role = p_role where room_id = p_room and user_id = target;
  if not found then return jsonb_build_object('ok', false, 'error', 'not_found'); end if;
  return jsonb_build_object('ok', true);
end $$;

create or replace function public.list_group_members(p_room uuid)
returns table (username text, display_name text, avatar_emoji text, avatar_color smallint, role text, is_me boolean)
language sql stable security definer set search_path = public
as $$
  select p.username, p.display_name, p.avatar_emoji, p.avatar_color, m.role, m.user_id = auth.uid()
  from room_members m join profiles p on p.user_id = m.user_id
  where m.room_id = p_room and public.is_room_member(p_room)
  order by (m.role = 'admin') desc, p.username;
$$;

-- Direct chat: ends it for both. Group: only removes me; if I was the last admin the longest-standing member
-- is promoted; if nobody is left the group is deleted.
create or replace function public.leave_room(p_room uuid)
returns void
language plpgsql security definer set search_path = public
as $$
declare uid uuid := auth.uid(); k text;
begin
  select r.kind into k from rooms r where r.id = p_room
    and exists (select 1 from room_members m where m.room_id = p_room and m.user_id = uid);
  if k is null then return; end if;
  if k = 'direct' then
    delete from rooms where id = p_room;
    return;
  end if;
  delete from room_members where room_id = p_room and user_id = uid;
  if not exists (select 1 from room_members where room_id = p_room) then
    delete from rooms where id = p_room;
  elsif not exists (select 1 from room_members where room_id = p_room and role = 'admin') then
    update room_members set role = 'admin'
     where room_id = p_room and user_id = (select user_id from room_members where room_id = p_room order by joined_at limit 1);
  end if;
end $$;

-- Admin deletes the whole group for everyone.
create or replace function public.end_group(p_room uuid)
returns void
language sql security definer set search_path = public
as $$
  delete from rooms where id = p_room and public._is_group_admin(p_room);
$$;

-- ───────────────────────── polls ─────────────────────────

-- p_id becomes the message id, so a retry after a dropped connection can't create two polls.
create or replace function public.create_poll(p_id uuid, p_room uuid, p_question text, p_options text[], p_multi boolean)
returns jsonb
language plpgsql security definer set search_path = public
as $$
declare uid uuid := auth.uid(); q text := trim(coalesce(p_question, '')); opts text[]; o text;
begin
  if uid is null then raise exception 'not_authenticated'; end if;
  if not exists (select 1 from rooms r where r.id = p_room and r.kind = 'group') or not public.is_room_member(p_room) then
    return jsonb_build_object('ok', false, 'error', 'not_found');
  end if;
  if exists (select 1 from polls where message_id = p_id) then return jsonb_build_object('ok', true); end if;
  if char_length(q) < 1 or char_length(q) > 200 then return jsonb_build_object('ok', false, 'error', 'bad_question'); end if;
  opts := '{}';
  foreach o in array coalesce(p_options, '{}') loop
    o := trim(o);
    if char_length(o) > 0 then
      if char_length(o) > 80 then return jsonb_build_object('ok', false, 'error', 'bad_option'); end if;
      opts := opts || o;
    end if;
  end loop;
  if coalesce(array_length(opts, 1), 0) < 2 or array_length(opts, 1) > 8 then
    return jsonb_build_object('ok', false, 'error', 'bad_options');
  end if;
  if public._rate_limited('poll', 20, interval '1 hour') then return jsonb_build_object('ok', false, 'error', 'rate_limited'); end if;

  insert into messages (id, room_id, sender_id, body, kind) values (p_id, p_room, uid, q, 'poll');
  insert into polls (room_id, message_id, question, options, multi, created_by)
  values (p_room, p_id, q, opts, coalesce(p_multi, false), uid);
  return jsonb_build_object('ok', true);
end $$;

-- Replaces my votes on this poll. Empty array = remove my vote.
create or replace function public.vote_poll(p_poll uuid, p_options int[])
returns jsonb
language plpgsql security definer set search_path = public
as $$
declare uid uuid := auth.uid(); p polls%rowtype; i int; opts int[];
begin
  select * into p from polls where id = p_poll;
  if not found or not public.is_room_member(p.room_id) then return jsonb_build_object('ok', false, 'error', 'not_found'); end if;
  if p.closed then return jsonb_build_object('ok', false, 'error', 'closed'); end if;
  select coalesce(array_agg(distinct x), '{}') into opts from unnest(coalesce(p_options, '{}')) x;
  if coalesce(array_length(opts, 1), 0) > 1 and not p.multi then return jsonb_build_object('ok', false, 'error', 'single_choice'); end if;
  foreach i in array opts loop
    if i < 0 or i >= array_length(p.options, 1) then return jsonb_build_object('ok', false, 'error', 'bad_option'); end if;
  end loop;

  delete from poll_votes where poll_id = p_poll and user_id = uid;
  foreach i in array opts loop
    insert into poll_votes (poll_id, room_id, user_id, option_idx) values (p_poll, p.room_id, uid, i);
  end loop;
  return jsonb_build_object('ok', true);
end $$;

create or replace function public.close_poll(p_poll uuid)
returns jsonb
language plpgsql security definer set search_path = public
as $$
declare p polls%rowtype;
begin
  select * into p from polls where id = p_poll;
  if not found or not public.is_room_member(p.room_id) then return jsonb_build_object('ok', false, 'error', 'not_found'); end if;
  if p.created_by <> auth.uid() and not public._is_group_admin(p.room_id) then
    return jsonb_build_object('ok', false, 'error', 'not_allowed');
  end if;
  update polls set closed = true where id = p_poll;
  return jsonb_build_object('ok', true);
end $$;

create or replace function public.get_polls(p_room uuid)
returns table (poll_id uuid, message_id uuid, question text, options text[], multi boolean, closed boolean,
               counts int[], mine int[])
language sql stable security definer set search_path = public
as $$
  select p.id, p.message_id, p.question, p.options, p.multi, p.closed,
         (select coalesce(array_agg((select count(*)::int from poll_votes v where v.poll_id = p.id and v.option_idx = g - 1) order by g), '{}')
            from generate_series(1, array_length(p.options, 1)) g),
         (select coalesce(array_agg(v.option_idx::int order by v.option_idx), '{}')
            from poll_votes v where v.poll_id = p.id and v.user_id = auth.uid())
  from polls p
  where p.room_id = p_room and public.is_room_member(p_room)
  order by p.created_at;
$$;

-- ───────────────────────── grants ─────────────────────────

revoke all on function
  public._is_group_admin(uuid), public._has_direct_chat(uuid, uuid),
  public.search_profiles(text), public.send_chat_request(text), public.list_chats(),
  public.create_group(text, text, int), public.update_group(uuid, text, text, int), public.list_contacts(),
  public.add_group_member(uuid, text), public.remove_group_member(uuid, text), public.set_member_role(uuid, text, text),
  public.list_group_members(uuid), public.leave_room(uuid), public.end_group(uuid),
  public.create_poll(uuid, uuid, text, text[], boolean), public.vote_poll(uuid, int[]),
  public.close_poll(uuid), public.get_polls(uuid)
  from public, anon, authenticated;

grant execute on function
  public._is_group_admin(uuid),  -- used inside the messages insert policy
  public.search_profiles(text), public.send_chat_request(text), public.list_chats(),
  public.create_group(text, text, int), public.update_group(uuid, text, text, int), public.list_contacts(),
  public.add_group_member(uuid, text), public.remove_group_member(uuid, text), public.set_member_role(uuid, text, text),
  public.list_group_members(uuid), public.leave_room(uuid), public.end_group(uuid),
  public.create_poll(uuid, uuid, text, text[], boolean), public.vote_poll(uuid, int[]),
  public.close_poll(uuid), public.get_polls(uuid)
  to authenticated;

alter publication supabase_realtime add table public.polls;
alter publication supabase_realtime add table public.poll_votes;
