-- FinChirp 0005: roles (user / moderator / admin). Roles live only on the server; the app reads its own role
-- and shows extra screens when it has one. Changing someone's role never needs a new APK.

alter table public.profiles
  add column role text not null default 'user' check (role in ('user', 'moderator', 'admin'));

create or replace function public._my_role()
returns text
language sql stable security definer set search_path = public
as $$
  select coalesce((select p.role from profiles p where p.user_id = auth.uid()), 'user');
$$;

-- Admin only. You can't change your own role (so the last admin can't lock everyone out by accident).
create or replace function public.admin_set_role(p_username text, p_role text)
returns jsonb
language plpgsql security definer set search_path = public
as $$
declare target uuid;
begin
  if public._my_role() <> 'admin' then return jsonb_build_object('ok', false, 'error', 'not_allowed'); end if;
  if p_role not in ('user', 'moderator', 'admin') then return jsonb_build_object('ok', false, 'error', 'bad_role'); end if;
  select p.user_id into target from profiles p
   where p.username = lower(trim(both '@' from trim(coalesce(p_username, ''))));
  if target is null then return jsonb_build_object('ok', false, 'error', 'not_found'); end if;
  if target = auth.uid() then return jsonb_build_object('ok', false, 'error', 'cannot_change_self'); end if;
  update profiles set role = p_role where user_id = target;
  return jsonb_build_object('ok', true);
end $$;

-- Staff list for the admin screen: admins and moderators only.
create or replace function public.list_staff()
returns table (username text, display_name text, role text)
language sql stable security definer set search_path = public
as $$
  select p.username, p.display_name, p.role from profiles p
  where p.role <> 'user' and public._my_role() in ('admin', 'moderator')
  order by (p.role = 'admin') desc, p.username;
$$;

revoke all on function public._my_role(), public.admin_set_role(text, text), public.list_staff()
  from public, anon, authenticated;
grant execute on function public._my_role(), public.admin_set_role(text, text), public.list_staff() to authenticated;
