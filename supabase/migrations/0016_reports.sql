-- 0016: reports and moderation. A report stores a snapshot of what was reported, so removing or editing
-- the content later does not erase the evidence. Chat messages are only ever seen by staff when a member
-- reports them (the reporter chooses to share that message and a few before it).

create table if not exists public.reports (
  id            uuid primary key default gen_random_uuid(),
  reporter      uuid references auth.users(id) on delete set null,
  target_type   text not null check (target_type in ('post', 'comment', 'project', 'project_comment', 'user', 'message')),
  target_id     text not null,
  reported_user uuid,
  reported_name text,
  reason        text not null check (reason in ('spam', 'harassment', 'hate', 'sexual', 'violence', 'scam', 'illegal', 'other')),
  details       text check (details is null or char_length(details) <= 300),
  snapshot      jsonb not null default '{}'::jsonb,
  status        text not null default 'open' check (status in ('open', 'dismissed', 'actioned')),
  handled_by    uuid references auth.users(id) on delete set null,
  handled_at    timestamptz,
  note          text,
  created_at    timestamptz not null default now()
);
create unique index if not exists reports_one_open_per_reporter
  on public.reports (reporter, target_type, target_id) where status = 'open';
create index if not exists reports_status_idx on public.reports (status, created_at desc);
create index if not exists reports_user_idx on public.reports (reported_user);
alter table public.reports enable row level security;
revoke all on public.reports from anon, authenticated;

create or replace function public.report_content(p_type text, p_id text, p_reason text, p_details text)
returns jsonb language plpgsql security definer set search_path = public as $$
declare
  uid uuid := auth.uid();
  author uuid; snap jsonb := '{}'::jsonb; room uuid; ctx jsonb;
  d text := nullif(left(trim(coalesce(p_details, '')), 300), '');
begin
  if uid is null then raise exception 'not_authenticated'; end if;
  if not exists (select 1 from profiles where user_id = uid) then return jsonb_build_object('ok', false, 'error', 'need_profile'); end if;
  if public._rate_limited('report', 10, interval '1 hour') then return jsonb_build_object('ok', false, 'error', 'rate_limited'); end if;

  if p_type = 'post' then
    select x.author, jsonb_build_object('text', x.body, 'image', x.image, 'at', x.created_at) into author, snap from posts x where x.id = p_id::uuid;
  elsif p_type = 'comment' then
    select x.author, jsonb_build_object('text', x.body, 'at', x.created_at, 'post', x.post_id) into author, snap from post_comments x where x.id = p_id::uuid;
  elsif p_type = 'project' then
    select x.author, jsonb_build_object('title', x.title, 'summary', x.summary, 'text', x.description, 'repo', x.repo_url, 'demo', x.demo_url, 'at', x.created_at)
      into author, snap from projects x where x.id = p_id::uuid;
  elsif p_type = 'project_comment' then
    select x.author, jsonb_build_object('text', x.body, 'at', x.created_at, 'project', x.project_id) into author, snap from project_comments x where x.id = p_id::uuid;
  elsif p_type = 'user' then
    select x.user_id, jsonb_build_object('display_name', x.display_name, 'bio', x.bio, 'avatar', x.avatar_emoji, 'banner', x.banner) into author, snap
      from profiles x where x.username = lower(p_id);
    if author is not null then p_id := author::text; end if;
  elsif p_type = 'message' then
    select m.sender_id, m.room_id, jsonb_build_object('text', m.body, 'at', m.created_at, 'kind', m.kind) into author, room, snap
      from messages m where m.id = p_id::uuid;
    if room is null or not public.is_room_member(room) then return jsonb_build_object('ok', false, 'error', 'not_found'); end if;
    select coalesce(jsonb_agg(jsonb_build_object('from', pp.username, 'text', c.body, 'at', c.created_at) order by c.created_at), '[]'::jsonb) into ctx
      from (select * from messages where room_id = room and created_at <= (snap->>'at')::timestamptz and id <> p_id::uuid
             order by created_at desc limit 5) c
      left join profiles pp on pp.user_id = c.sender_id;
    snap := snap || jsonb_build_object('context_before', ctx, 'room_kind', (select kind from rooms where id = room));
  else
    return jsonb_build_object('ok', false, 'error', 'bad_type');
  end if;

  if author is null then return jsonb_build_object('ok', false, 'error', 'not_found'); end if;
  if author = uid then return jsonb_build_object('ok', false, 'error', 'own_content'); end if;
  if p_type <> 'message' and not public._can_see(author) then return jsonb_build_object('ok', false, 'error', 'not_found'); end if;

  begin
    insert into reports (reporter, target_type, target_id, reported_user, reported_name, reason, details, snapshot)
    values (uid, p_type, p_id, author, (select username from profiles where user_id = author), p_reason, d, snap);
  exception when unique_violation then
    return jsonb_build_object('ok', false, 'error', 'already_reported');
  end;
  return jsonb_build_object('ok', true);
end $$;

create or replace function public.admin_list_reports(p_status text, p_limit int)
returns table (id uuid, target_type text, target_id text, reporter_name text, reported_name text, reason text, details text,
               snapshot jsonb, status text, created_at timestamptz, handled_by_name text, note text, other_open bigint)
language plpgsql security definer set search_path = public as $$
begin
  if public._my_role() not in ('admin', 'moderator') then raise exception 'not allowed'; end if;
  return query
    select r.id, r.target_type, r.target_id, (select username from profiles where user_id = r.reporter), r.reported_name,
           r.reason, r.details, r.snapshot, r.status, r.created_at, (select username from profiles where user_id = r.handled_by), r.note,
           (select count(*) from reports o where o.reported_user = r.reported_user and o.status = 'open' and o.id <> r.id)
      from reports r
     where (coalesce(p_status, '') = '' or r.status = p_status)
     order by r.created_at desc limit least(greatest(coalesce(p_limit, 50), 1), 200);
end $$;

-- p_action: dismiss | remove (deletes the reported post/comment/project) | actioned (handled some other way)
create or replace function public.admin_resolve_report(p_id uuid, p_action text, p_note text)
returns jsonb language plpgsql security definer set search_path = public as $$
declare r reports%rowtype; n text := nullif(left(trim(coalesce(p_note, '')), 300), '');
begin
  if public._my_role() not in ('admin', 'moderator') then return jsonb_build_object('ok', false, 'error', 'not_allowed'); end if;
  if p_action not in ('dismiss', 'remove', 'actioned') then return jsonb_build_object('ok', false, 'error', 'bad_action'); end if;
  if p_action <> 'dismiss' and n is null then return jsonb_build_object('ok', false, 'error', 'note_required'); end if;
  select * into r from reports where id = p_id and status = 'open' for update;
  if not found then return jsonb_build_object('ok', false, 'error', 'not_found'); end if;

  if p_action = 'remove' then
    if r.target_type = 'post' then delete from posts where id = r.target_id::uuid;
    elsif r.target_type = 'comment' then delete from post_comments where id = r.target_id::uuid;
    elsif r.target_type = 'project' then delete from projects where id = r.target_id::uuid;
    elsif r.target_type = 'project_comment' then delete from project_comments where id = r.target_id::uuid;
    else return jsonb_build_object('ok', false, 'error', 'cannot_remove');
    end if;
  end if;

  update reports set status = case when p_action = 'dismiss' then 'dismissed' else 'actioned' end,
         handled_by = auth.uid(), handled_at = now(), note = n where id = p_id;
  perform public._audit(r.reported_user, 'report_' || p_action, jsonb_build_object('report', p_id, 'type', r.target_type, 'reason', r.reason),
                        jsonb_build_object('status', case when p_action = 'dismiss' then 'dismissed' else 'actioned' end), n, 'ok');
  return jsonb_build_object('ok', true);
end $$;

revoke all on function public.report_content(text, text, text, text), public.admin_list_reports(text, int), public.admin_resolve_report(uuid, text, text) from public, anon;
grant execute on function public.report_content(text, text, text, text), public.admin_list_reports(text, int), public.admin_resolve_report(uuid, text, text) to authenticated;
