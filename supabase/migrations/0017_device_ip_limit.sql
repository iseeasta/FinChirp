-- 0017: soft IP limit on new accounts. The network address is NOT used to identify anyone (many people share one
-- address on mobile data, hostel or college wifi). It only caps how many NEW accounts one address can create per day.
-- Only a salted hash of the address is kept.
alter table public.device_bindings add column if not exists ip_hash text;
create index if not exists device_bindings_ip on public.device_bindings (ip_hash, bound_at);

create or replace function public._client_ip_hash() returns text
language plpgsql stable security definer set search_path = public as $$
declare hdr jsonb; ip text;
begin
  begin hdr := nullif(current_setting('request.headers', true), '')::jsonb; exception when others then hdr := null; end;
  ip := trim(split_part(coalesce(hdr->>'x-forwarded-for', hdr->>'cf-connecting-ip', ''), ',', 1));
  if ip = '' then return null; end if;
  return encode(sha256(convert_to('finchirp-ip:' || ip, 'UTF8')), 'hex');
end $$;

create or replace function public.bind_device(p_device text, p_move boolean default false)
returns text language plpgsql security definer set search_path = public as $$
declare me uuid := auth.uid(); h text; owner uuid; mine text; iph text := public._client_ip_hash();
begin
  if me is null then raise exception 'not signed in'; end if;
  if p_device is null or char_length(p_device) < 8 then raise exception 'bad device'; end if;
  h := encode(sha256(convert_to('finchirp-device:' || p_device, 'UTF8')), 'hex');
  select user_id into owner from device_bindings where device_hash = h;
  select device_hash into mine from device_bindings where user_id = me;

  if owner = me then return 'ok'; end if;

  if owner is not null then
    if public._has_google(owner) and not p_move then return 'taken'; end if;
    if public._has_google(owner) and p_move and not public._has_google(me) then return 'taken'; end if;
    delete from device_bindings where user_id = owner;
  end if;

  if mine is not null then
    if p_move and public._has_google(me) then
      update device_bindings set device_hash = h, bound_at = now(), ip_hash = coalesce(iph, ip_hash) where user_id = me;
      return 'ok';
    end if;
    return 'other_device';
  end if;

  -- brand-new binding: cap new accounts per network address per day (shared wifi gets some room)
  if iph is not null and (select count(*) from device_bindings where ip_hash = iph and bound_at > now() - interval '24 hours') >= 5 then
    return 'ip_limited';
  end if;
  insert into device_bindings (user_id, device_hash, ip_hash) values (me, h, iph);
  return 'ok';
end $$;

revoke all on function public._client_ip_hash() from public, anon, authenticated;
revoke all on function public.bind_device(text, boolean) from public, anon;
grant execute on function public.bind_device(text, boolean) to authenticated;
