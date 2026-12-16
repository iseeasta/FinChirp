-- Social layer: richer profiles, follows, posts, stories, presence + its privacy switches.
-- Tables are closed to direct access; everything goes through SECURITY DEFINER functions.

alter table public.profiles
  add column if not exists location text not null default '' check (char_length(location) <= 40),
  add column if not exists birth_date date check (birth_date is null or (birth_date <= current_date - interval '13 years' and birth_date > date '1900-01-01')),
  add column if not exists interests text not null default '' check (char_length(interests) <= 80),
  add column if not exists show_online boolean not null default true,
  add column if not exists show_last_seen boolean not null default true,
  add column if not exists show_story_views boolean not null default true,
  add column if not exists last_seen_at timestamptz;

create table if not exists public.follows (
  follower   uuid not null references auth.users(id) on delete cascade,
  followee   uuid not null references auth.users(id) on delete cascade,
  created_at timestamptz not null default now(),
  primary key (follower, followee),
  check (follower <> followee)
);
create index if not exists follows_followee_idx on public.follows (followee);

create table if not exists public.posts (
  id         uuid primary key default gen_random_uuid(),
  author     uuid not null references auth.users(id) on delete cascade,
  body       text not null default '' check (char_length(body) <= 500),
  image      text check (image is null or image ~ '^[0-9a-f-]{36}/[0-9a-f-]{36}\.jpg$'),
  created_at timestamptz not null default now(),
  check (char_length(body) > 0 or image is not null)
);
create index if not exists posts_author_idx on public.posts (author, created_at desc);
create index if not exists posts_time_idx on public.posts (created_at desc);

create table if not exists public.stories (
  id         uuid primary key default gen_random_uuid(),
  author     uuid not null references auth.users(id) on delete cascade,
  body       text not null default '' check (char_length(body) <= 200),
  image      text check (image is null or image ~ '^[0-9a-f-]{36}/[0-9a-f-]{36}\.jpg$'),
  bg         smallint not null default 0 check (bg between 0 and 7),
  created_at timestamptz not null default now(),
  expires_at timestamptz not null default now() + interval '24 hours',
  check (char_length(body) > 0 or image is not null)
);
create index if not exists stories_author_idx on public.stories (author, created_at desc);

create table if not exists public.story_views (
  story_id  uuid not null references public.stories(id) on delete cascade,
  viewer    uuid not null references auth.users(id) on delete cascade,
  viewed_at timestamptz not null default now(),
  primary key (story_id, viewer)
);

alter table public.follows enable row level security;
alter table public.posts enable row level security;
alter table public.stories enable row level security;
alter table public.story_views enable row level security;

-- ───── helpers ─────
create or replace function public._blocked_between(a uuid, b uuid)
returns boolean language sql stable security definer set search_path = public as $$
  select exists (select 1 from blocks where (blocker = a and blocked = b) or (blocker = b and blocked = a));
$$;

-- Can I see this person's posts/stories/profile card? (visible = findable, me, followed by me, or sharing a chat; never when blocked)
create or replace function public._can_see(p_user uuid)
returns boolean language sql stable security definer set search_path = public as $$
  select auth.uid() is not null and not public._blocked_between(auth.uid(), p_user) and (
    p_user = auth.uid()
    or exists (select 1 from profiles p where p.user_id = p_user and p.discoverable)
    or exists (select 1 from follows f where f.follower = auth.uid() and f.followee = p_user)
    or public.shares_room_with(p_user));
$$;

-- ───── profile details and privacy ─────
create or replace function public.set_profile_details(p_location text, p_birth date, p_interests text)
returns void language plpgsql security definer set search_path = public as $$
begin
  if auth.uid() is null then raise exception 'not signed in'; end if;
  update profiles set location = left(trim(coalesce(p_location, '')), 40),
                      birth_date = p_birth,
                      interests = left(trim(coalesce(p_interests, '')), 80),
                      updated_at = now()
   where user_id = auth.uid();
end $$;

create or replace function public.set_presence_settings(p_online boolean, p_last_seen boolean, p_story_views boolean)
returns void language plpgsql security definer set search_path = public as $$
begin
  if auth.uid() is null then raise exception 'not signed in'; end if;
  update profiles set show_online = p_online, show_last_seen = p_last_seen, show_story_views = p_story_views
   where user_id = auth.uid();
end $$;

create or replace function public.touch_presence()
returns void language sql security definer set search_path = public as $$
  update profiles set last_seen_at = now() where user_id = auth.uid();
$$;

-- Online / last seen for people I share a chat with or follow. Hiding is mutual: if I hide mine, I don't see theirs.
create or replace function public.get_presence(p_usernames text[])
returns table (username text, online boolean, last_seen timestamptz)
language sql stable security definer set search_path = public as $$
  select p.username,
         case when p.show_online and me.show_online then p.last_seen_at > now() - interval '90 seconds' end,
         case when p.show_last_seen and me.show_last_seen then p.last_seen_at end
    from profiles p, profiles me
   where me.user_id = auth.uid()
     and p.username = any (p_usernames)
     and p.user_id <> auth.uid()
     and not public._blocked_between(auth.uid(), p.user_id)
     and (public.shares_room_with(p.user_id)
          or exists (select 1 from follows f where f.follower = auth.uid() and f.followee = p.user_id));
$$;

-- ───── profile card ─────
create or replace function public.get_profile_card(p_username text)
returns table (username text, display_name text, avatar_emoji text, avatar_color smallint, bio text,
               banner text, avatar_border text, location text, age int, interests text, joined timestamptz,
               posts bigint, followers bigint, following bigint, i_follow boolean, is_me boolean)
language sql stable security definer set search_path = public as $$
  select p.username, p.display_name, p.avatar_emoji, p.avatar_color, p.bio, p.banner, p.avatar_border,
         p.location, case when p.birth_date is null then null else extract(year from age(p.birth_date))::int end,
         p.interests, p.created_at,
         (select count(*) from posts x where x.author = p.user_id),
         (select count(*) from follows f where f.followee = p.user_id),
         (select count(*) from follows f where f.follower = p.user_id),
         exists (select 1 from follows f where f.follower = auth.uid() and f.followee = p.user_id),
         p.user_id = auth.uid()
    from profiles p
   where p.username = lower(p_username) and public._can_see(p.user_id);
$$;

-- People I follow who also follow them (shown as "mutual").
create or replace function public.get_mutuals(p_username text)
returns table (username text, display_name text, avatar_emoji text, avatar_color smallint)
language sql stable security definer set search_path = public as $$
  select m.username, m.display_name, m.avatar_emoji, m.avatar_color
    from profiles t
    join follows b on b.followee = t.user_id
    join follows a on a.followee = b.follower and a.follower = auth.uid()
    join profiles m on m.user_id = b.follower
   where t.username = lower(p_username) and public._can_see(t.user_id)
     and not public._blocked_between(auth.uid(), m.user_id)
   limit 40;
$$;

-- ───── follows ─────
create or replace function public.follow_user(p_username text)
returns void language plpgsql security definer set search_path = public as $$
declare t uuid;
begin
  select user_id into t from profiles where username = lower(p_username);
  if t is null or t = auth.uid() or not public._can_see(t) then raise exception 'not found'; end if;
  if public._rate_limited('follow', 60, interval '1 hour') then raise exception 'slow down'; end if;
  insert into follows (follower, followee) values (auth.uid(), t) on conflict do nothing;
end $$;

create or replace function public.unfollow_user(p_username text)
returns void language sql security definer set search_path = public as $$
  delete from follows where follower = auth.uid()
     and followee = (select user_id from profiles where username = lower(p_username));
$$;

create or replace function public.list_follows(p_username text, p_kind text)
returns table (username text, display_name text, avatar_emoji text, avatar_color smallint, i_follow boolean)
language sql stable security definer set search_path = public as $$
  select o.username, o.display_name, o.avatar_emoji, o.avatar_color,
         exists (select 1 from follows f2 where f2.follower = auth.uid() and f2.followee = o.user_id)
    from profiles t
    join follows f on (case when p_kind = 'followers' then f.followee else f.follower end) = t.user_id
    join profiles o on o.user_id = (case when p_kind = 'followers' then f.follower else f.followee end)
   where t.username = lower(p_username) and public._can_see(t.user_id)
     and not public._blocked_between(auth.uid(), o.user_id)
   order by f.created_at desc limit 200;
$$;

-- ───── posts ─────
create or replace function public.create_post(p_body text, p_image text)
returns uuid language plpgsql security definer set search_path = public as $$
declare pid uuid;
begin
  if auth.uid() is null then raise exception 'not signed in'; end if;
  if p_image is not null and split_part(p_image, '/', 1) <> auth.uid()::text then raise exception 'bad image'; end if;
  if public._rate_limited('post', 20, interval '1 hour') then raise exception 'slow down'; end if;
  insert into posts (author, body, image) values (auth.uid(), trim(coalesce(p_body, '')), p_image) returning id into pid;
  return pid;
end $$;

create or replace function public.delete_post(p_id uuid)
returns text language plpgsql security definer set search_path = public as $$
declare img text;
begin
  delete from posts where id = p_id and author = auth.uid() returning image into img;
  return img;
end $$;

-- p_author null = the public feed (everyone I'm allowed to see); otherwise one person's posts.
create or replace function public.list_posts(p_author text, p_before timestamptz, p_limit int)
returns table (id uuid, username text, display_name text, avatar_emoji text, avatar_color smallint,
               avatar_border text, body text, image text, created_at timestamptz, mine boolean)
language sql stable security definer set search_path = public as $$
  select x.id, p.username, p.display_name, p.avatar_emoji, p.avatar_color, p.avatar_border,
         x.body, x.image, x.created_at, x.author = auth.uid()
    from posts x join profiles p on p.user_id = x.author
   where public._can_see(x.author)
     and (p_author is null or p.username = lower(p_author))
     and (p_before is null or x.created_at < p_before)
   order by x.created_at desc
   limit least(greatest(coalesce(p_limit, 20), 1), 50);
$$;

-- ───── stories ─────
create or replace function public.create_story(p_body text, p_image text, p_bg int)
returns uuid language plpgsql security definer set search_path = public as $$
declare sid uuid;
begin
  if auth.uid() is null then raise exception 'not signed in'; end if;
  if p_image is not null and split_part(p_image, '/', 1) <> auth.uid()::text then raise exception 'bad image'; end if;
  if public._rate_limited('story', 20, interval '1 day') then raise exception 'slow down'; end if;
  insert into stories (author, body, image, bg) values (auth.uid(), trim(coalesce(p_body, '')), p_image, coalesce(p_bg, 0)) returning id into sid;
  return sid;
end $$;

create or replace function public.delete_story(p_id uuid)
returns text language plpgsql security definer set search_path = public as $$
declare img text;
begin
  delete from stories where id = p_id and author = auth.uid() returning image into img;
  return img;
end $$;

-- Live stories from me, people I follow and people I chat with.
create or replace function public.list_stories()
returns table (id uuid, username text, display_name text, avatar_emoji text, avatar_color smallint,
               avatar_border text, body text, image text, bg smallint, created_at timestamptz, seen boolean, mine boolean)
language sql stable security definer set search_path = public as $$
  select s.id, p.username, p.display_name, p.avatar_emoji, p.avatar_color, p.avatar_border,
         s.body, s.image, s.bg, s.created_at,
         exists (select 1 from story_views v where v.story_id = s.id and v.viewer = auth.uid()) or s.author = auth.uid(),
         s.author = auth.uid()
    from stories s join profiles p on p.user_id = s.author
   where s.expires_at > now()
     and not public._blocked_between(auth.uid(), s.author)
     and (s.author = auth.uid()
          or exists (select 1 from follows f where f.follower = auth.uid() and f.followee = s.author)
          or public.shares_room_with(s.author))
   order by s.created_at;
$$;

create or replace function public.view_story(p_id uuid)
returns void language plpgsql security definer set search_path = public as $$
declare a uuid;
begin
  select s.author into a from stories s where s.id = p_id and s.expires_at > now();
  if a is null or a = auth.uid() or public._blocked_between(auth.uid(), a) then return; end if;
  -- people who hide their views are not recorded (and can't see who viewed theirs)
  if not (select show_story_views from profiles where user_id = auth.uid()) then return; end if;
  insert into story_views (story_id, viewer) values (p_id, auth.uid()) on conflict do nothing;
end $$;

create or replace function public.list_story_viewers(p_id uuid)
returns table (username text, display_name text, avatar_emoji text, avatar_color smallint, viewed_at timestamptz)
language sql stable security definer set search_path = public as $$
  select p.username, p.display_name, p.avatar_emoji, p.avatar_color, v.viewed_at
    from story_views v join profiles p on p.user_id = v.viewer
   where v.story_id = p_id
     and exists (select 1 from stories s where s.id = p_id and s.author = auth.uid())
     and (select show_story_views from profiles where user_id = auth.uid())
   order by v.viewed_at desc;
$$;

-- ───── grants ─────
revoke all on function
  public._blocked_between(uuid, uuid), public._can_see(uuid),
  public.set_profile_details(text, date, text), public.set_presence_settings(boolean, boolean, boolean),
  public.touch_presence(), public.get_presence(text[]), public.get_profile_card(text), public.get_mutuals(text),
  public.follow_user(text), public.unfollow_user(text), public.list_follows(text, text),
  public.create_post(text, text), public.delete_post(uuid), public.list_posts(text, timestamptz, int),
  public.create_story(text, text, int), public.delete_story(uuid), public.list_stories(),
  public.view_story(uuid), public.list_story_viewers(uuid)
  from public, anon, authenticated;
grant execute on function
  public.set_profile_details(text, date, text), public.set_presence_settings(boolean, boolean, boolean),
  public.touch_presence(), public.get_presence(text[]), public.get_profile_card(text), public.get_mutuals(text),
  public.follow_user(text), public.unfollow_user(text), public.list_follows(text, text),
  public.create_post(text, text), public.delete_post(uuid), public.list_posts(text, timestamptz, int),
  public.create_story(text, text, int), public.delete_story(uuid), public.list_stories(),
  public.view_story(uuid), public.list_story_viewers(uuid)
  to authenticated;

-- ───── storage ─────
-- Upserting a file needs a SELECT policy as well (this was why profile banner uploads failed).
drop policy if exists profile_read_own on storage.objects;
create policy profile_read_own on storage.objects for select to authenticated
  using (bucket_id = 'profile' and (storage.foldername(name))[1] = auth.uid()::text);

insert into storage.buckets (id, name, public, file_size_limit)
values ('posts', 'posts', true, 2097152)
on conflict (id) do update set public = true, file_size_limit = 2097152;

drop policy if exists posts_read_own on storage.objects;
drop policy if exists posts_write_own on storage.objects;
drop policy if exists posts_update_own on storage.objects;
drop policy if exists posts_delete_own on storage.objects;
create policy posts_read_own on storage.objects for select to authenticated
  using (bucket_id = 'posts' and (storage.foldername(name))[1] = auth.uid()::text);
create policy posts_write_own on storage.objects for insert to authenticated
  with check (bucket_id = 'posts' and (storage.foldername(name))[1] = auth.uid()::text);
create policy posts_update_own on storage.objects for update to authenticated
  using (bucket_id = 'posts' and (storage.foldername(name))[1] = auth.uid()::text);
create policy posts_delete_own on storage.objects for delete to authenticated
  using (bucket_id = 'posts' and (storage.foldername(name))[1] = auth.uid()::text);
