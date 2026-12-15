-- FinChirp 0006: block someone you already chat with (Chat Info > Block user).
-- Blocking ends the direct chat for both people, so no messages can be exchanged afterwards.
create or replace function public.block_user(p_username text)
returns jsonb
language plpgsql security definer set search_path = public
as $$
declare uid uuid := auth.uid(); target uuid;
begin
  if uid is null then raise exception 'not_authenticated'; end if;
  select p.user_id into target from profiles p
   where p.username = lower(trim(both '@' from trim(coalesce(p_username, ''))));
  if target is null or target = uid then return jsonb_build_object('ok', false, 'error', 'not_found'); end if;

  insert into blocks (blocker, blocked) values (uid, target) on conflict do nothing;
  update chat_requests set status = 'declined', responded_at = now()
   where status = 'pending' and ((from_user = uid and to_user = target) or (from_user = target and to_user = uid));
  delete from rooms r
   where r.kind = 'direct'
     and exists (select 1 from room_members a where a.room_id = r.id and a.user_id = uid)
     and exists (select 1 from room_members b where b.room_id = r.id and b.user_id = target);
  return jsonb_build_object('ok', true);
end $$;

revoke all on function public.block_user(text) from public, anon, authenticated;
grant execute on function public.block_user(text) to authenticated;
