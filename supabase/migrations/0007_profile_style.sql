-- Profile look: banner, animated avatar border, and custom photos.
-- Custom photos live in Supabase Storage (bucket "profile", one 1 MB JPEG per kind per user);
-- the profile only stores a short pointer, so no RPC that returns avatar_emoji needs to change:
--   avatar_emoji = "@c:<user id>:<version>"   custom photo
--   banner       = "p:<preset>"  or  "c:<user id>:<version>"

alter table public.profiles
  add column if not exists banner text not null default 'p:night',
  add column if not exists avatar_border text not null default 'glow';

alter table public.profiles drop constraint if exists profiles_banner_check;
alter table public.profiles add constraint profiles_banner_check check (char_length(banner) between 3 and 60);
alter table public.profiles drop constraint if exists profiles_avatar_border_check;
alter table public.profiles add constraint profiles_avatar_border_check check (avatar_border in
  ('none','glow','spin','pulse','sakura','neon','rainbow'));

-- a custom photo pointer is longer than the old 16-char limit
alter table public.profiles drop constraint if exists profiles_avatar_emoji_check;
alter table public.profiles add constraint profiles_avatar_emoji_check check (char_length(avatar_emoji) between 1 and 64);

create or replace function public.set_profile_style(p_banner text, p_border text)
returns jsonb language plpgsql security definer set search_path = public as $$
declare uid uuid := auth.uid();
begin
  if uid is null then raise exception 'not_authenticated'; end if;
  if p_border not in ('none','glow','spin','pulse','sakura','neon','rainbow') then
    return jsonb_build_object('ok', false, 'error', 'bad_border');
  end if;
  -- only presets, or a photo that belongs to me
  if not (p_banner ~ '^p:[a-z]{2,12}$' or p_banner ~ ('^c:' || uid::text || ':[0-9]{1,13}$')) then
    return jsonb_build_object('ok', false, 'error', 'bad_banner');
  end if;
  update profiles set banner = p_banner, avatar_border = p_border where user_id = uid;
  return jsonb_build_object('ok', true);
end $$;

-- A profile as others see it (chat info). Visible to me, to anyone discoverable, and to people I share a chat with.
create or replace function public.get_public_profile(p_username text)
returns table (username text, display_name text, avatar_emoji text, avatar_color smallint, bio text, banner text, avatar_border text)
language sql stable security definer set search_path = public as $$
  select p.username, p.display_name, p.avatar_emoji, p.avatar_color, p.bio, p.banner, p.avatar_border
    from profiles p
   where p.username = lower(p_username)
     and auth.uid() is not null
     and not exists (select 1 from blocks b where (b.blocker = p.user_id and b.blocked = auth.uid()))
     and (p.user_id = auth.uid() or p.discoverable
          or exists (select 1 from room_members a join room_members c on a.room_id = c.room_id
                      where a.user_id = auth.uid() and c.user_id = p.user_id));
$$;

revoke all on function public.set_profile_style(text, text) from public, anon;
revoke all on function public.get_public_profile(text) from public, anon;
grant execute on function public.set_profile_style(text, text) to authenticated;
grant execute on function public.get_public_profile(text) to authenticated;

-- Storage bucket for custom photos: public read (they are profile pictures), writes only inside my own folder.
insert into storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
values ('profile', 'profile', true, 1048576, array['image/jpeg'])
on conflict (id) do update set public = true, file_size_limit = 1048576, allowed_mime_types = array['image/jpeg'];

drop policy if exists profile_write_own on storage.objects;
drop policy if exists profile_update_own on storage.objects;
drop policy if exists profile_delete_own on storage.objects;
create policy profile_write_own on storage.objects for insert to authenticated
  with check (bucket_id = 'profile' and (storage.foldername(name))[1] = auth.uid()::text);
create policy profile_update_own on storage.objects for update to authenticated
  using (bucket_id = 'profile' and (storage.foldername(name))[1] = auth.uid()::text);
create policy profile_delete_own on storage.objects for delete to authenticated
  using (bucket_id = 'profile' and (storage.foldername(name))[1] = auth.uid()::text);

-- 0008 follow-up (applied by hand): the type check rejected uploads, so the bucket now accepts any type up to 2 MB.
-- update storage.buckets set allowed_mime_types = null, file_size_limit = 2097152 where id = 'profile';
