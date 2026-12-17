-- Verified + BOT badges, and an immutable admin audit log. Only platform admins (profiles.role = 'admin')
-- can change badges. Users can never set these on themselves: there is no client-writable path.

alter table public.profiles
  add column if not exists verified boolean not null default false,
  add column if not exists verified_category text,
  add column if not exists verified_until timestamptz,
  add column if not exists is_bot boolean not null default false,
  add column if not exists bot_category text,
  add column if not exists bot_description text;

create table if not exists public.admin_audit (
  id bigserial primary key,
  actor uuid references auth.users(id) on delete set null,
  actor_name text,
  target uuid,
  target_name text,
  action text not null,
  prev jsonb,
  new jsonb,
  reason text,
  result text not null default 'ok',
  created_at timestamptz not null default now()
);
alter table public.admin_audit enable row level security;

create or replace function public._audit_immutable() returns trigger language plpgsql as $$
begin raise exception 'audit records cannot be changed'; end $$;
drop trigger if exists admin_audit_no_change on public.admin_audit;
create trigger admin_audit_no_change before update or delete on public.admin_audit
  for each row execute function public._audit_immutable();

create or replace function public._is_verified(p profiles) returns boolean
language sql immutable as $$ select p.verified and (p.verified_until is null or p.verified_until > now()) $$;

create or replace function public._audit(p_target uuid, p_action text, p_prev jsonb, p_new jsonb, p_reason text, p_result text)
returns void language plpgsql security definer set search_path = public as $$
begin
  insert into admin_audit (actor, actor_name, target, target_name, action, prev, new, reason, result)
  values (auth.uid(), (select username from profiles where user_id = auth.uid()), p_target,
          (select username from profiles where user_id = p_target), p_action, p_prev, p_new, left(p_reason, 300), p_result);
end $$;

create or replace function public._find_target(p_q text) returns uuid
language plpgsql stable security definer set search_path = public as $$
declare q text := lower(trim(both '@' from trim(coalesce(p_q, ''))));
        t uuid;
begin
  if q ~ '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$' then
    select user_id into t from profiles where user_id = q::uuid;
  else
    select user_id into t from profiles where username = q;
  end if;
  return t;
end $$;

-- Admin lookup by username or user id.
create or replace function public.admin_find_user(p_query text)
returns table (user_id uuid, username text, display_name text, role text, created_at timestamptz,
               verified boolean, verified_category text, verified_until timestamptz,
               is_bot boolean, bot_category text, bot_description text)
language plpgsql security definer set search_path = public as $$
declare t uuid;
begin
  if public._my_role() <> 'admin' then raise exception 'not allowed'; end if;
  t := public._find_target(p_query);
  return query select p.user_id, p.username, p.display_name, p.role, p.created_at,
                      public._is_verified(p), p.verified_category, p.verified_until,
                      p.is_bot, p.bot_category, p.bot_description
                 from profiles p where p.user_id = t;
end $$;

create or replace function public.admin_set_verified(p_user text, p_verified boolean, p_category text, p_reason text, p_until timestamptz)
returns jsonb language plpgsql security definer set search_path = public as $$
declare t uuid; old jsonb;
begin
  if public._my_role() <> 'admin' then return jsonb_build_object('ok', false, 'error', 'not_allowed'); end if;
  t := public._find_target(p_user);
  if t is null then return jsonb_build_object('ok', false, 'error', 'not_found'); end if;
  if coalesce(trim(p_reason), '') = '' then return jsonb_build_object('ok', false, 'error', 'reason_required'); end if;
  select jsonb_build_object('verified', verified, 'category', verified_category, 'until', verified_until) into old from profiles where user_id = t;
  update profiles set verified = p_verified,
         verified_category = case when p_verified then nullif(left(trim(coalesce(p_category, '')), 40), '') else null end,
         verified_until = case when p_verified then p_until else null end
   where user_id = t;
  perform public._audit(t, case when p_verified then 'verify_grant' else 'verify_revoke' end, old,
                        jsonb_build_object('verified', p_verified, 'category', p_category, 'until', p_until), p_reason, 'ok');
  return jsonb_build_object('ok', true);
end $$;

create or replace function public.admin_set_bot(p_user text, p_bot boolean, p_category text, p_description text, p_reason text)
returns jsonb language plpgsql security definer set search_path = public as $$
declare t uuid; old jsonb;
begin
  if public._my_role() <> 'admin' then return jsonb_build_object('ok', false, 'error', 'not_allowed'); end if;
  t := public._find_target(p_user);
  if t is null then return jsonb_build_object('ok', false, 'error', 'not_found'); end if;
  if coalesce(trim(p_reason), '') = '' then return jsonb_build_object('ok', false, 'error', 'reason_required'); end if;
  select jsonb_build_object('is_bot', is_bot, 'category', bot_category, 'description', bot_description) into old from profiles where user_id = t;
  update profiles set is_bot = p_bot,
         bot_category = case when p_bot then nullif(left(trim(coalesce(p_category, '')), 40), '') else null end,
         bot_description = case when p_bot then nullif(left(trim(coalesce(p_description, '')), 200), '') else null end
   where user_id = t;
  perform public._audit(t, case when p_bot then 'bot_set' else 'bot_remove' end, old,
                        jsonb_build_object('is_bot', p_bot, 'category', p_category, 'description', p_description), p_reason, 'ok');
  return jsonb_build_object('ok', true);
end $$;

create or replace function public.admin_list_audit(p_target text, p_limit int)
returns table (id bigint, actor_name text, target_name text, action text, prev jsonb, new jsonb, reason text, result text, created_at timestamptz)
language plpgsql security definer set search_path = public as $$
declare t uuid;
begin
  if public._my_role() <> 'admin' then raise exception 'not allowed'; end if;
  if coalesce(trim(p_target), '') <> '' then t := public._find_target(p_target); end if;
  return query select a.id, a.actor_name, a.target_name, a.action, a.prev, a.new, a.reason, a.result, a.created_at
                 from admin_audit a where (coalesce(trim(p_target), '') = '' or a.target = t)
                order by a.id desc limit least(greatest(coalesce(p_limit, 50), 1), 200);
end $$;

-- Role changes are audited too.
create or replace function public.admin_set_role(p_username text, p_role text)
returns jsonb language plpgsql security definer set search_path = public as $$
declare target uuid; oldrole text;
begin
  if public._my_role() <> 'admin' then return jsonb_build_object('ok', false, 'error', 'not_allowed'); end if;
  if p_role not in ('user', 'moderator', 'admin') then return jsonb_build_object('ok', false, 'error', 'bad_role'); end if;
  target := public._find_target(p_username);
  if target is null then return jsonb_build_object('ok', false, 'error', 'not_found'); end if;
  if target = auth.uid() then return jsonb_build_object('ok', false, 'error', 'cannot_change_self'); end if;
  select role into oldrole from profiles where user_id = target;
  update profiles set role = p_role where user_id = target;
  perform public._audit(target, 'role_change', jsonb_build_object('role', oldrole), jsonb_build_object('role', p_role), 'role change', 'ok');
  return jsonb_build_object('ok', true);
end $$;

-- Badge info for the BOT sheet.
create or replace function public.badge_info(p_username text)
returns table (is_bot boolean, bot_category text, bot_description text, verified boolean, verified_category text)
language sql stable security definer set search_path = public as $$
  select p.is_bot, p.bot_category, p.bot_description, public._is_verified(p), p.verified_category
    from profiles p where p.username = lower(p_username);
$$;

-- Badges exposed in profile card, feed, post and comments.
drop function if exists public.get_profile_card(text);
create function public.get_profile_card(p_username text)
returns table (username text, display_name text, avatar_emoji text, avatar_color smallint, bio text,
               banner text, avatar_border text, location text, age int, interests text, joined timestamptz,
               posts bigint, followers bigint, following bigint, i_follow boolean, is_me boolean,
               verified boolean, is_bot boolean, bot_category text)
language sql stable security definer set search_path = public as $$
  select p.username, p.display_name, p.avatar_emoji, p.avatar_color, p.bio, p.banner, p.avatar_border,
         p.location, case when p.birth_date is null then null else extract(year from age(p.birth_date))::int end,
         p.interests, p.created_at,
         (select count(*) from posts x where x.author = p.user_id),
         (select count(*) from follows f where f.followee = p.user_id),
         (select count(*) from follows f where f.follower = p.user_id),
         exists (select 1 from follows f where f.follower = auth.uid() and f.followee = p.user_id),
         p.user_id = auth.uid(),
         public._is_verified(p), p.is_bot, p.bot_category
    from profiles p
   where p.username = lower(p_username) and public._can_see(p.user_id);
$$;

drop function if exists public.feed_posts(text, text, text, timestamptz, int);
create function public.feed_posts(p_author text, p_mode text, p_query text, p_before timestamptz, p_limit int)
returns table (id uuid, username text, display_name text, avatar_emoji text, avatar_color smallint,
               avatar_border text, body text, image text, created_at timestamptz, mine boolean,
               like_count int, comment_count int, liked_by_me boolean, verified boolean, is_bot boolean)
language sql stable security definer set search_path = public as $$
  select x.id, p.username, p.display_name, p.avatar_emoji, p.avatar_color, p.avatar_border,
         x.body, x.image, x.created_at, x.author = auth.uid(),
         (select count(*)::int from post_likes l where l.post_id = x.id),
         (select count(*)::int from post_comments c where c.post_id = x.id),
         exists (select 1 from post_likes l where l.post_id = x.id and l.user_id = auth.uid()),
         public._is_verified(p), p.is_bot
    from posts x join profiles p on p.user_id = x.author
   where public._can_see(x.author)
     and (p_author is null or p.username = lower(p_author))
     and (p_before is null or x.created_at < p_before)
     and (p_query is null or trim(p_query) = '' or x.body ilike '%' || replace(replace(replace(trim(p_query), '\', '\\'), '%', '\%'), '_', '\_') || '%')
     and (coalesce(p_mode, 'foryou') <> 'following'
          or x.author = auth.uid()
          or exists (select 1 from follows f where f.follower = auth.uid() and f.followee = x.author))
     and (coalesce(p_mode, 'foryou') <> 'popular' or x.created_at > now() - interval '14 days')
   order by case when p_mode = 'popular' then
              (select count(*) from post_likes l where l.post_id = x.id) * 2
            + (select count(*) from post_comments c where c.post_id = x.id) end desc nulls last,
            x.created_at desc
   limit least(greatest(coalesce(p_limit, 20), 1), 50);
$$;

drop function if exists public.get_post(uuid);
create function public.get_post(p_id uuid)
returns table (id uuid, username text, display_name text, avatar_emoji text, avatar_color smallint,
               avatar_border text, body text, image text, created_at timestamptz, mine boolean,
               like_count int, comment_count int, liked_by_me boolean, verified boolean, is_bot boolean)
language sql stable security definer set search_path = public as $$
  select x.id, p.username, p.display_name, p.avatar_emoji, p.avatar_color, p.avatar_border,
         x.body, x.image, x.created_at, x.author = auth.uid(),
         (select count(*)::int from post_likes l where l.post_id = x.id),
         (select count(*)::int from post_comments c where c.post_id = x.id),
         exists (select 1 from post_likes l where l.post_id = x.id and l.user_id = auth.uid()),
         public._is_verified(p), p.is_bot
    from posts x join profiles p on p.user_id = x.author
   where x.id = p_id and public._can_see(x.author);
$$;

drop function if exists public.list_comments(uuid, text);
create function public.list_comments(p_post uuid, p_sort text)
returns table (id uuid, username text, display_name text, avatar_emoji text, avatar_color smallint,
               avatar_border text, body text, created_at timestamptz, mine boolean, verified boolean, is_bot boolean)
language sql stable security definer set search_path = public as $$
  select c.id, p.username, p.display_name, p.avatar_emoji, p.avatar_color, p.avatar_border,
         c.body, c.created_at, c.author = auth.uid(), public._is_verified(p), p.is_bot
    from post_comments c join profiles p on p.user_id = c.author
    join posts x on x.id = c.post_id
   where c.post_id = p_post and public._can_see(x.author)
     and not public._blocked_between(auth.uid(), c.author)
   order by case when p_sort = 'old' then c.created_at end asc, c.created_at desc
   limit 200;
$$;

revoke all on function public._audit(uuid, text, jsonb, jsonb, text, text), public._find_target(text), public._is_verified(profiles) from public, anon, authenticated;
revoke all on function public.admin_find_user(text), public.admin_set_verified(text, boolean, text, text, timestamptz),
  public.admin_set_bot(text, boolean, text, text, text), public.admin_list_audit(text, int), public.badge_info(text),
  public.get_profile_card(text), public.feed_posts(text, text, text, timestamptz, int), public.get_post(uuid),
  public.list_comments(uuid, text) from public, anon;
grant execute on function public.admin_find_user(text), public.admin_set_verified(text, boolean, text, text, timestamptz),
  public.admin_set_bot(text, boolean, text, text, text), public.admin_list_audit(text, int), public.badge_info(text),
  public.get_profile_card(text), public.feed_posts(text, text, text, timestamptz, int), public.get_post(uuid),
  public.list_comments(uuid, text) to authenticated;
-- profiles.verified/is_bot must not be client-writable
revoke update (verified, verified_category, verified_until, is_bot, bot_category, bot_description) on public.profiles from authenticated, anon;
