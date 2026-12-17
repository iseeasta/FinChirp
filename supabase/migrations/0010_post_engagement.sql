-- Likes, comments and a richer feed (modes, search) for posts. Everything goes through
-- SECURITY DEFINER functions; tables have RLS on and no policies.

create table if not exists public.post_likes (
  post_id uuid not null references public.posts(id) on delete cascade,
  user_id uuid not null references auth.users(id) on delete cascade,
  created_at timestamptz not null default now(),
  primary key (post_id, user_id)
);
create index if not exists post_likes_user on public.post_likes(user_id);
alter table public.post_likes enable row level security;

create table if not exists public.post_comments (
  id uuid primary key default gen_random_uuid(),
  post_id uuid not null references public.posts(id) on delete cascade,
  author uuid not null references auth.users(id) on delete cascade,
  body text not null check (char_length(body) between 1 and 300),
  created_at timestamptz not null default now()
);
create index if not exists post_comments_post on public.post_comments(post_id, created_at);
alter table public.post_comments enable row level security;

create or replace function public.feed_posts(p_author text, p_mode text, p_query text, p_before timestamptz, p_limit int)
returns table (id uuid, username text, display_name text, avatar_emoji text, avatar_color smallint,
               avatar_border text, body text, image text, created_at timestamptz, mine boolean,
               like_count int, comment_count int, liked_by_me boolean)
language sql stable security definer set search_path = public as $$
  select x.id, p.username, p.display_name, p.avatar_emoji, p.avatar_color, p.avatar_border,
         x.body, x.image, x.created_at, x.author = auth.uid(),
         (select count(*)::int from post_likes l where l.post_id = x.id),
         (select count(*)::int from post_comments c where c.post_id = x.id),
         exists (select 1 from post_likes l where l.post_id = x.id and l.user_id = auth.uid())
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

create or replace function public.get_post(p_id uuid)
returns table (id uuid, username text, display_name text, avatar_emoji text, avatar_color smallint,
               avatar_border text, body text, image text, created_at timestamptz, mine boolean,
               like_count int, comment_count int, liked_by_me boolean)
language sql stable security definer set search_path = public as $$
  select x.id, p.username, p.display_name, p.avatar_emoji, p.avatar_color, p.avatar_border,
         x.body, x.image, x.created_at, x.author = auth.uid(),
         (select count(*)::int from post_likes l where l.post_id = x.id),
         (select count(*)::int from post_comments c where c.post_id = x.id),
         exists (select 1 from post_likes l where l.post_id = x.id and l.user_id = auth.uid())
    from posts x join profiles p on p.user_id = x.author
   where x.id = p_id and public._can_see(x.author);
$$;

create or replace function public.toggle_like(p_post uuid)
returns table (liked boolean, like_count int)
language plpgsql security definer set search_path = public as $$
declare a uuid; now_liked boolean;
begin
  if auth.uid() is null then raise exception 'not signed in'; end if;
  select author into a from posts where id = p_post;
  if a is null or not public._can_see(a) then raise exception 'not found'; end if;
  if public._rate_limited('like', 300, interval '1 hour') then raise exception 'slow down'; end if;
  if exists (select 1 from post_likes where post_id = p_post and user_id = auth.uid()) then
    delete from post_likes where post_id = p_post and user_id = auth.uid();
    now_liked := false;
  else
    insert into post_likes (post_id, user_id) values (p_post, auth.uid());
    now_liked := true;
  end if;
  return query select now_liked, (select count(*)::int from post_likes where post_id = p_post);
end $$;

create or replace function public.add_comment(p_post uuid, p_body text)
returns uuid language plpgsql security definer set search_path = public as $$
declare a uuid; cid uuid; b text := trim(coalesce(p_body, ''));
begin
  if auth.uid() is null then raise exception 'not signed in'; end if;
  if char_length(b) not between 1 and 300 then raise exception 'bad comment'; end if;
  select author into a from posts where id = p_post;
  if a is null or not public._can_see(a) then raise exception 'not found'; end if;
  if public._rate_limited('comment', 60, interval '1 hour') then raise exception 'slow down'; end if;
  insert into post_comments (post_id, author, body) values (p_post, auth.uid(), b) returning id into cid;
  return cid;
end $$;

create or replace function public.list_comments(p_post uuid, p_sort text)
returns table (id uuid, username text, display_name text, avatar_emoji text, avatar_color smallint,
               avatar_border text, body text, created_at timestamptz, mine boolean)
language sql stable security definer set search_path = public as $$
  select c.id, p.username, p.display_name, p.avatar_emoji, p.avatar_color, p.avatar_border,
         c.body, c.created_at, c.author = auth.uid()
    from post_comments c join profiles p on p.user_id = c.author
    join posts x on x.id = c.post_id
   where c.post_id = p_post and public._can_see(x.author)
     and not public._blocked_between(auth.uid(), c.author)
   order by case when p_sort = 'old' then c.created_at end asc, c.created_at desc
   limit 200;
$$;

create or replace function public.delete_comment(p_id uuid)
returns void language plpgsql security definer set search_path = public as $$
begin
  delete from post_comments c
   where c.id = p_id
     and (c.author = auth.uid() or exists (select 1 from posts x where x.id = c.post_id and x.author = auth.uid()));
end $$;

revoke all on function public.feed_posts(text, text, text, timestamptz, int) from public, anon;
revoke all on function public.get_post(uuid) from public, anon;
revoke all on function public.toggle_like(uuid) from public, anon;
revoke all on function public.add_comment(uuid, text) from public, anon;
revoke all on function public.list_comments(uuid, text) from public, anon;
revoke all on function public.delete_comment(uuid) from public, anon;
grant execute on function public.feed_posts(text, text, text, timestamptz, int) to authenticated;
grant execute on function public.get_post(uuid) to authenticated;
grant execute on function public.toggle_like(uuid) to authenticated;
grant execute on function public.add_comment(uuid, text) to authenticated;
grant execute on function public.list_comments(uuid, text) to authenticated;
grant execute on function public.delete_comment(uuid) to authenticated;
