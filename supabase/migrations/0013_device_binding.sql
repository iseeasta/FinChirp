-- One phone, one account. The app sends Android's per-device id; only its SHA-256 is stored.
-- Honest limits: ANDROID_ID changes on factory reset, and a rooted/modified client can fake it.
-- This stops casual duplicates and app-data cloning; it is not hard proof of identity.

create table if not exists public.device_bindings (
  user_id uuid primary key references auth.users(id) on delete cascade,
  device_hash text not null unique,
  bound_at timestamptz not null default now()
);
alter table public.device_bindings enable row level security;
revoke all on public.device_bindings from anon, authenticated;

create or replace function public._has_google(p_user uuid) returns boolean
language sql stable security definer set search_path = public, auth as $$
  select exists (select 1 from auth.identities i where i.user_id = p_user and i.provider = 'google');
$$;

-- Returns 'ok' | 'taken' | 'other_device'.
--   taken        this phone already belongs to another account that is backed up with Google
--   other_device this account is bound to a different phone (e.g. cloned app data)
-- p_move = true only right after the user signed in with Google on this phone: moves the account here.
create or replace function public.bind_device(p_device text, p_move boolean default false)
returns text language plpgsql security definer set search_path = public as $$
declare me uuid := auth.uid(); h text; owner uuid; mine text;
begin
  if me is null then raise exception 'not signed in'; end if;
  if p_device is null or char_length(p_device) < 8 then raise exception 'bad device'; end if;
  h := encode(sha256(convert_to('finchirp-device:' || p_device, 'UTF8')), 'hex');
  select user_id into owner from device_bindings where device_hash = h;
  select device_hash into mine from device_bindings where user_id = me;

  if owner = me then return 'ok'; end if;

  if owner is not null then
    -- phone belongs to someone else
    if public._has_google(owner) and not p_move then return 'taken'; end if;
    if public._has_google(owner) and p_move and not public._has_google(me) then return 'taken'; end if;
    -- orphan (never backed up) or Google-proven mover: free the phone
    delete from device_bindings where user_id = owner;
  end if;

  if mine is not null then
    if p_move and public._has_google(me) then
      update device_bindings set device_hash = h, bound_at = now() where user_id = me;
      return 'ok';
    end if;
    return 'other_device';
  end if;

  insert into device_bindings (user_id, device_hash) values (me, h);
  return 'ok';
end $$;

revoke all on function public._has_google(uuid), public.bind_device(text, boolean) from public, anon, authenticated;
grant execute on function public.bind_device(text, boolean) to authenticated;
