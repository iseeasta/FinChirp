-- Projects (showcase pages) + per-post "comments off". Same security model as posts: RLS on, no policies,
-- everything through SECURITY DEFINER functions with _can_see / block checks.

alter table public.posts add column if not exists comments_off boolean not null default false;

create table if not exists public.projects (
  id uuid primary key default gen_random_uuid(),
  author uuid not null references auth.users(id) on delete cascade,
  title text not null check (char_length(title) between 1 and 80),
  summary text not null default '' check (char_length(summary) <= 160),
  description text not null default '' check (char_length(description) <= 2000),
  stack text[] not null default '{}' check (cardinality(stack) <= 8),
  repo_url text check (repo_url is null or (repo_url ~ '^https://' and char_length(repo_url) <= 200)),
  demo_url text check (demo_url is null or (demo_url ~ '^https://' and char_length(demo_url) <= 200)),
  status text not null default 'in_progress' check (status in ('idea', 'in_progress', 'released')),
  version text check (version is null or char_length(version) <= 20),
  changelog text not null default '' check (char_length(changelog) <= 1000),
  cover smallint not null default 0 check (cover between 0 and 7),
  created_at timestamptz not null default now()
);
create index if not exists projects_author on public.projects(author, created_at desc);
alter table public.projects enable row level security;

create table if not exists public.project_likes (
  project_id uuid not null references public.projects(id) on delete cascade,
  user_id uuid not null references auth.users(id) on delete cascade,
  primary key (project_id, user_id)
);
create table if not exists public.project_saves (
  project_id uuid not null references public.projects(id) on delete cascade,
  user_id uuid not null references auth.users(id) on delete cascade,
  created_at timestamptz not null default now(),
  primary key (project_id, user_id)
);
create table if not exists public.project_comments (
  id uuid primary key default gen_random_uuid(),
  project_id uuid not null references public.projects(id) on delete cascade,
  author uuid not null references auth.users(id) on delete cascade,
  body text not null check (char_length(body) between 1 and 300),
  created_at timestamptz not null default now()
);
create index if not exists project_comments_p on public.project_comments(project_id, created_at);
alter table public.project_likes enable row level security;
alter table public.project_saves enable row level security;
alter table public.project_comments enable row level security;

-- posts: comments-off support
drop function if exists public.create_post(text, text);
create function public.create_post(p_body text, p_image text, p_comments_off boolean default false)
returns uuid language plpgsql security definer set search_path = public as $$
declare pid uuid;
begin
  if auth.uid() is null then raise exception 'not signed in'; end if;
  if p_image is not null and split_part(p_image, '/', 1) <> auth.uid()::text then raise exception 'bad image'; end if;
  if public._rate_limited('post', 20, interval '1 hour') then raise exception 'slow down'; end if;
  insert into posts (author, body, image, comments_off)
  values (auth.uid(), trim(coalesce(p_body, '')), p_image, coalesce(p_comments_off, false)) returning id into pid;
  return pid;
end $$;

create or replace function public.add_comment(p_post uuid, p_body text)
returns uuid language plpgsql security definer set search_path = public as $$
declare a uuid; off boolean; cid uuid; b text := trim(coalesce(p_body, ''));
begin
  if auth.uid() is null then raise exception 'not signed in'; end if;
  if char_length(b) not between 1 and 300 then raise exception 'bad comment'; end if;
  select author, comments_off into a, off from posts where id = p_post;
  if a is null or not public._can_see(a) then raise exception 'not found'; end if;
  if off then raise exception 'comments off'; end if;
  if public._rate_limited('comment', 60, interval '1 hour') then raise exception 'slow down'; end if;
  insert into post_comments (post_id, author, body) values (p_post, auth.uid(), b) returning id into cid;
  return cid;
end $$;

drop function if exists public.feed_posts(text, text, text, timestamptz, int);
create function public.feed_posts(p_author text, p_mode text, p_query text, p_before timestamptz, p_limit int)
returns table (id uuid, username text, display_name text, avatar_emoji text, avatar_color smallint,
               avatar_border text, body text, image text, created_at timestamptz, mine boolean,
               like_count int, comment_count int, liked_by_me boolean, verified boolean, is_bot boolean, comments_off boolean)
language sql stable security definer set search_path = public as $$
  select x.id, p.username, p.display_name, p.avatar_emoji, p.avatar_color, p.avatar_border,
         x.body, x.image, x.created_at, x.author = auth.uid(),
         (select count(*)::int from post_likes l where l.post_id = x.id),
         (select count(*)::int from post_comments c where c.post_id = x.id),
         exists (select 1 from post_likes l where l.post_id = x.id and l.user_id = auth.uid()),
         public._is_verified(p), p.is_bot, x.comments_off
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
               like_count int, comment_count int, liked_by_me boolean, verified boolean, is_bot boolean, comments_off boolean)
language sql stable security definer set search_path = public as $$
  select x.id, p.username, p.display_name, p.avatar_emoji, p.avatar_color, p.avatar_border,
         x.body, x.image, x.created_at, x.author = auth.uid(),
         (select count(*)::int from post_likes l where l.post_id = x.id),
         (select count(*)::int from post_comments c where c.post_id = x.id),
         exists (select 1 from post_likes l where l.post_id = x.id and l.user_id = auth.uid()),
         public._is_verified(p), p.is_bot, x.comments_off
    from posts x join profiles p on p.user_id = x.author
   where x.id = p_id and public._can_see(x.author);
$$;

-- projects
create or replace function public.create_project(p_title text, p_summary text, p_description text, p_stack text[],
  p_repo text, p_demo text, p_status text, p_version text, p_changelog text, p_cover int)
returns uuid language plpgsql security definer set search_path = public as $$
declare pid uuid;
begin
  if auth.uid() is null then raise exception 'not signed in'; end if;
  if public._rate_limited('project', 10, interval '1 day') then raise exception 'slow down'; end if;
  insert into projects (author, title, summary, description, stack, repo_url, demo_url, status, version, changelog, cover)
  values (auth.uid(), trim(p_title), trim(coalesce(p_summary, '')), trim(coalesce(p_description, '')),
          coalesce((select array_agg(left(trim(s), 24)) from unnest(coalesce(p_stack, '{}')) s where trim(s) <> ''), '{}'),
          nullif(trim(coalesce(p_repo, '')), ''), nullif(trim(coalesce(p_demo, '')), ''),
          coalesce(p_status, 'in_progress'), nullif(trim(coalesce(p_version, '')), ''), trim(coalesce(p_changelog, '')),
          coalesce(p_cover, 0)) returning id into pid;
  return pid;
end $$;

create or replace function public.delete_project(p_id uuid)
returns void language sql security definer set search_path = public as $$
  delete from projects where id = p_id and author = auth.uid();
$$;

create or replace function public.list_projects(p_id uuid, p_author text, p_mode text, p_query text, p_limit int)
returns table (id uuid, username text, display_name text, avatar_emoji text, avatar_color smallint, avatar_border text,
               verified boolean, is_bot boolean, title text, summary text, description text, stack text[],
               repo_url text, demo_url text, status text, version text, changelog text, cover smallint,
               created_at timestamptz, mine boolean, like_count int, comment_count int, save_count int,
               liked_by_me boolean, saved_by_me boolean)
language sql stable security definer set search_path = public as $$
  select x.id, p.username, p.display_name, p.avatar_emoji, p.avatar_color, p.avatar_border,
         public._is_verified(p), p.is_bot, x.title, x.summary, x.description, x.stack,
         x.repo_url, x.demo_url, x.status, x.version, x.changelog, x.cover,
         x.created_at, x.author = auth.uid(),
         (select count(*)::int from project_likes l where l.project_id = x.id),
         (select count(*)::int from project_comments c where c.project_id = x.id),
         (select count(*)::int from project_saves s where s.project_id = x.id),
         exists (select 1 from project_likes l where l.project_id = x.id and l.user_id = auth.uid()),
         exists (select 1 from project_saves s where s.project_id = x.id and s.user_id = auth.uid())
    from projects x join profiles p on p.user_id = x.author
   where public._can_see(x.author)
     and (p_id is null or x.id = p_id)
     and (p_author is null or p.username = lower(p_author))
     and (p_query is null or trim(p_query) = '' or x.title ilike '%' || replace(replace(replace(trim(p_query), '\', '\\'), '%', '\%'), '_', '\_') || '%'
          or x.summary ilike '%' || replace(replace(replace(trim(p_query), '\', '\\'), '%', '\%'), '_', '\_') || '%'
          or array_to_string(x.stack, ' ') ilike '%' || replace(replace(replace(trim(p_query), '\', '\\'), '%', '\%'), '_', '\_') || '%')
     and (coalesce(p_mode, 'recent') <> 'following'
          or x.author = auth.uid()
          or exists (select 1 from follows f where f.follower = auth.uid() and f.followee = x.author))
     and (coalesce(p_mode, 'recent') <> 'saved'
          or exists (select 1 from project_saves s where s.project_id = x.id and s.user_id = auth.uid()))
   order by case when p_mode = 'popular' then
              (select count(*) from project_likes l where l.project_id = x.id) * 2
            + (select count(*) from project_saves s where s.project_id = x.id)
            + (select count(*) from project_comments c where c.project_id = x.id) end desc nulls last,
            x.created_at desc
   limit least(greatest(coalesce(p_limit, 20), 1), 50);
$$;

create or replace function public.toggle_project_like(p_id uuid)
returns table (liked boolean, like_count int)
language plpgsql security definer set search_path = public as $$
declare a uuid; now_liked boolean;
begin
  if auth.uid() is null then raise exception 'not signed in'; end if;
  select author into a from projects where id = p_id;
  if a is null or not public._can_see(a) then raise exception 'not found'; end if;
  if public._rate_limited('like', 300, interval '1 hour') then raise exception 'slow down'; end if;
  if exists (select 1 from project_likes where project_id = p_id and user_id = auth.uid()) then
    delete from project_likes where project_id = p_id and user_id = auth.uid(); now_liked := false;
  else
    insert into project_likes values (p_id, auth.uid()); now_liked := true;
  end if;
  return query select now_liked, (select count(*)::int from project_likes where project_id = p_id);
end $$;

create or replace function public.toggle_project_save(p_id uuid)
returns table (saved boolean, save_count int)
language plpgsql security definer set search_path = public as $$
declare a uuid; now_saved boolean;
begin
  if auth.uid() is null then raise exception 'not signed in'; end if;
  select author into a from projects where id = p_id;
  if a is null or not public._can_see(a) then raise exception 'not found'; end if;
  if public._rate_limited('like', 300, interval '1 hour') then raise exception 'slow down'; end if;
  if exists (select 1 from project_saves where project_id = p_id and user_id = auth.uid()) then
    delete from project_saves where project_id = p_id and user_id = auth.uid(); now_saved := false;
  else
    insert into project_saves (project_id, user_id) values (p_id, auth.uid()); now_saved := true;
  end if;
  return query select now_saved, (select count(*)::int from project_saves where project_id = p_id);
end $$;

create or replace function public.add_project_comment(p_id uuid, p_body text)
returns uuid language plpgsql security definer set search_path = public as $$
declare a uuid; cid uuid; b text := trim(coalesce(p_body, ''));
begin
  if auth.uid() is null then raise exception 'not signed in'; end if;
  if char_length(b) not between 1 and 300 then raise exception 'bad comment'; end if;
  select author into a from projects where id = p_id;
  if a is null or not public._can_see(a) then raise exception 'not found'; end if;
  if public._rate_limited('comment', 60, interval '1 hour') then raise exception 'slow down'; end if;
  insert into project_comments (project_id, author, body) values (p_id, auth.uid(), b) returning id into cid;
  return cid;
end $$;

create or replace function public.list_project_comments(p_id uuid, p_sort text)
returns table (id uuid, username text, display_name text, avatar_emoji text, avatar_color smallint,
               avatar_border text, body text, created_at timestamptz, mine boolean, verified boolean, is_bot boolean)
language sql stable security definer set search_path = public as $$
  select c.id, p.username, p.display_name, p.avatar_emoji, p.avatar_color, p.avatar_border,
         c.body, c.created_at, c.author = auth.uid(), public._is_verified(p), p.is_bot
    from project_comments c join profiles p on p.user_id = c.author
    join projects x on x.id = c.project_id
   where c.project_id = p_id and public._can_see(x.author)
     and not public._blocked_between(auth.uid(), c.author)
   order by case when p_sort = 'old' then c.created_at end asc, c.created_at desc
   limit 200;
$$;

create or replace function public.delete_project_comment(p_id uuid)
returns void language sql security definer set search_path = public as $$
  delete from project_comments c where c.id = p_id
    and (c.author = auth.uid() or exists (select 1 from projects x where x.id = c.project_id and x.author = auth.uid()));
$$;

do $$ declare f text; begin
  foreach f in array array[
    'create_post(text, text, boolean)', 'add_comment(uuid, text)',
    'feed_posts(text, text, text, timestamptz, int)', 'get_post(uuid)',
    'create_project(text, text, text, text[], text, text, text, text, text, int)', 'delete_project(uuid)',
    'list_projects(uuid, text, text, text, int)', 'toggle_project_like(uuid)', 'toggle_project_save(uuid)',
    'add_project_comment(uuid, text)', 'list_project_comments(uuid, text)', 'delete_project_comment(uuid)']
  loop
    execute format('revoke all on function public.%s from public, anon', f);
    execute format('grant execute on function public.%s to authenticated', f);
  end loop;
end $$;
revoke all on public.projects, public.project_likes, public.project_saves, public.project_comments from anon, authenticated;
