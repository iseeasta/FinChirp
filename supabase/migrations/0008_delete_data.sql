-- Self-service deletion: a signed-in user can erase their own messages or their whole account.
-- Only ever touches rows owned by auth.uid().

create or replace function public.delete_my_messages()
returns integer
language plpgsql security definer set search_path = public as $$
declare n integer;
begin
  if auth.uid() is null then raise exception 'not signed in'; end if;
  delete from public.messages where sender_id = auth.uid();
  get diagnostics n = row_count;
  return n;
end $$;

create or replace function public.delete_my_account()
returns void
language plpgsql security definer set search_path = public, auth as $$
declare uid uuid := auth.uid(); rec record;
begin
  if uid is null then raise exception 'not signed in'; end if;
  -- leave every chat properly (ends 1:1 chats, hands groups to another admin or removes them if empty)
  for rec in select room_id from public.room_members where user_id = uid loop
    perform public.leave_room(rec.room_id);
  end loop;
  delete from public.messages where sender_id = uid;
  -- rooms.created_by cascades, so hand surviving groups to a remaining member instead of losing them
  update public.rooms r set created_by = (
    select m.user_id from public.room_members m where m.room_id = r.id order by (m.role = 'admin') desc, m.joined_at limit 1)
  where r.created_by = uid and exists (select 1 from public.room_members m where m.room_id = r.id);
  -- the auth row cascades to profile, requests, blocks, tokens, memberships
  delete from auth.users where id = uid;
end $$;

revoke all on function public.delete_my_messages() from public, anon;
revoke all on function public.delete_my_account() from public, anon;
grant execute on function public.delete_my_messages() to authenticated;
grant execute on function public.delete_my_account() to authenticated;
