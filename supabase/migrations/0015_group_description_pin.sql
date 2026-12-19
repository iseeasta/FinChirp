-- 0015: group description and one pinned message per group (admins set them; members read).
alter table public.rooms
  add column if not exists description text check (description is null or char_length(description) <= 200),
  add column if not exists pinned_message uuid references public.messages(id) on delete set null;

create or replace function public.set_group_description(p_room uuid, p_description text)
returns jsonb language plpgsql security definer set search_path = public as $$
declare d text := nullif(trim(coalesce(p_description, '')), '');
begin
  if auth.uid() is null then raise exception 'not_authenticated'; end if;
  if not public._is_group_admin(p_room) then return jsonb_build_object('ok', false, 'error', 'not_admin'); end if;
  if d is not null and char_length(d) > 200 then return jsonb_build_object('ok', false, 'error', 'too_long'); end if;
  update rooms set description = d where id = p_room and kind = 'group';
  return jsonb_build_object('ok', true);
end $$;

-- p_message null = unpin
create or replace function public.pin_message(p_room uuid, p_message uuid)
returns jsonb language plpgsql security definer set search_path = public as $$
begin
  if auth.uid() is null then raise exception 'not_authenticated'; end if;
  if not public._is_group_admin(p_room) then return jsonb_build_object('ok', false, 'error', 'not_admin'); end if;
  if p_message is not null and not exists (select 1 from messages m where m.id = p_message and m.room_id = p_room and m.kind = 'text') then
    return jsonb_build_object('ok', false, 'error', 'bad_message');
  end if;
  update rooms set pinned_message = p_message where id = p_room and kind = 'group';
  return jsonb_build_object('ok', true);
end $$;

create or replace function public.group_extras(p_room uuid)
returns table (description text, pinned_id uuid, pinned_body text, pinned_by text)
language sql stable security definer set search_path = public as $$
  select r.description, m.id, left(m.body, 300), mem.display_name
    from rooms r
    left join messages m on m.id = r.pinned_message
    left join profiles mem on mem.user_id = m.sender_id
   where r.id = p_room and public.is_room_member(p_room);
$$;

revoke all on function public.set_group_description(uuid, text), public.pin_message(uuid, uuid), public.group_extras(uuid) from public, anon;
grant execute on function public.set_group_description(uuid, text), public.pin_message(uuid, uuid), public.group_extras(uuid) to authenticated;
