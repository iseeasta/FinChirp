-- Push notification device tokens. Clients never touch this table directly:
-- they call register_push_token(). Only the notify Edge Function (service role) reads it.

create table public.device_tokens (
  user_id    uuid primary key references auth.users(id) on delete cascade,
  token      text not null unique check (char_length(token) between 20 and 4096),
  updated_at timestamptz not null default now()
);

alter table public.device_tokens enable row level security;   -- no policies => no client access
revoke all on public.device_tokens from anon, authenticated;

create or replace function public.register_push_token(p_token text)
returns void
language plpgsql security definer set search_path = public
as $$
declare uid uuid := auth.uid();
begin
  if uid is null then raise exception 'not_authenticated'; end if;

  -- A token belongs to one physical app install. If it was registered under an older
  -- anonymous identity (reinstall / start over), drop that row so the old identity
  -- stops receiving pushes meant for this phone.
  delete from device_tokens where token = p_token and user_id <> uid;

  insert into device_tokens (user_id, token) values (uid, p_token)
  on conflict (user_id) do update set token = excluded.token, updated_at = now();
end $$;

revoke all on function public.register_push_token(text) from public, anon;
grant execute on function public.register_push_token(text) to authenticated;
