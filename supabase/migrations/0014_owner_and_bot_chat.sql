-- 0014: owner mark, bot avatars on a flower pattern, and real (labelled) bot replies in chat.

-- ───── owner mark: shown for platform admins ─────
drop function if exists public.badge_info(text);
create function public.badge_info(p_username text)
returns table (is_bot boolean, bot_category text, bot_description text, verified boolean, verified_category text, owner boolean)
language sql stable security definer set search_path = public as $$
  select p.is_bot, p.bot_category, p.bot_description, public._is_verified(p), p.verified_category, p.role = 'admin'
    from profiles p where p.username = lower(p_username);
$$;

drop function if exists public.get_profile_card(text);
create function public.get_profile_card(p_username text)
returns table (username text, display_name text, avatar_emoji text, avatar_color smallint, bio text,
               banner text, avatar_border text, location text, age int, interests text, joined timestamptz,
               posts bigint, followers bigint, following bigint, i_follow boolean, is_me boolean,
               verified boolean, is_bot boolean, bot_category text, owner boolean)
language sql stable security definer set search_path = public as $$
  select p.username, p.display_name, p.avatar_emoji, p.avatar_color, p.bio, p.banner, p.avatar_border,
         p.location, case when p.birth_date is null then null else extract(year from age(p.birth_date))::int end,
         p.interests, p.created_at,
         (select count(*) from posts x where x.author = p.user_id),
         (select count(*) from follows f where f.followee = p.user_id),
         (select count(*) from follows f where f.follower = p.user_id),
         exists (select 1 from follows f where f.follower = auth.uid() and f.followee = p.user_id),
         p.user_id = auth.uid(),
         public._is_verified(p), p.is_bot, p.bot_category, p.role = 'admin'
    from profiles p
   where p.username = lower(p_username) and public._can_see(p.user_id);
$$;
revoke all on function public.badge_info(text), public.get_profile_card(text) from public, anon;
grant execute on function public.badge_info(text), public.get_profile_card(text) to authenticated;

-- ───── bot avatars: prefix tells the app to draw the emoji on a flower pattern ─────
update public.profiles set avatar_emoji = '✿' || avatar_emoji
 where is_bot and avatar_emoji not like '✿%' and char_length(avatar_emoji) < 15;

-- ───── bots talk back (only when someone writes to them; always labelled as automated) ─────
create or replace function public._bot_say(p_room uuid, p_bot uuid, p_body text)
returns void language plpgsql security definer set search_path = public as $$
begin
  insert into messages (id, room_id, sender_id, body, created_at)
  values (gen_random_uuid(), p_room, p_bot, left(p_body, 2000), clock_timestamp() + interval '400 milliseconds');
end $$;

-- A chat request to a bot is accepted automatically and answered with a short hello.
create or replace function public._bot_on_request()
returns trigger language plpgsql security definer set search_path = public as $$
declare b profiles%rowtype; rid uuid;
begin
  select * into b from profiles where user_id = new.to_user and is_bot;
  if not found then return new; end if;
  rid := public._accept_request(new.id, new.to_user);
  if rid is not null then
    perform public._bot_say(rid, b.user_id,
      'Hi, I am ' || b.display_name || ', an automated bot account (not a person). I post about ' || coalesce(b.bot_category, 'tech') ||
      E'.\nSend /help to see what I can do.');
  end if;
  return new;
end $$;
drop trigger if exists bot_on_request on public.chat_requests;
create trigger bot_on_request after insert on public.chat_requests
  for each row execute function public._bot_on_request();

-- Commands: /help /about /projects /tip. Anything else gets a short pointer at most every 10 minutes.
create or replace function public._bot_on_message()
returns trigger language plpgsql security definer set search_path = public as $$
declare b profiles%rowtype; cmd text; txt text; recent int; last_at timestamptz;
begin
  if exists (select 1 from profiles where user_id = new.sender_id and is_bot) then return new; end if;
  if (select count(*) from room_members where room_id = new.room_id) <> 2 then return new; end if;
  select p.* into b from room_members m join profiles p on p.user_id = m.user_id
   where m.room_id = new.room_id and p.is_bot limit 1;
  if not found then return new; end if;
  select count(*) into recent from messages where room_id = new.room_id and sender_id = b.user_id and created_at > now() - interval '1 hour';
  if recent >= 30 then return new; end if;

  cmd := lower(split_part(trim(new.body), ' ', 1));
  if cmd = '/help' then
    txt := E'I am an automated bot. Commands:\n/about  who I am\n/projects  my sample projects\n/tip  a tip from my posts';
  elsif cmd = '/about' then
    txt := coalesce(b.bot_description, 'Automated FinChirp bot.') || E'\nCategory: ' || coalesce(b.bot_category, 'general') ||
           E'\nI do not read or store anything beyond what you send me here.';
  elsif cmd = '/projects' then
    select string_agg('• ' || pr.title || ' (' || replace(pr.status, '_', ' ') || ') - ' || pr.summary, E'\n' order by pr.created_at desc)
      into txt from projects pr where pr.author = b.user_id;
    txt := coalesce(txt, 'No projects yet.');
  elsif cmd = '/tip' then
    select po.body into txt from posts po where po.author = b.user_id order by random() limit 1;
    txt := coalesce(txt, 'No tips yet.');
  else
    select max(created_at) into last_at from messages where room_id = new.room_id and sender_id = b.user_id;
    if last_at is not null and last_at > now() - interval '10 minutes' then return new; end if;
    txt := 'I am a bot, so I only understand commands. Send /help to see them.';
  end if;
  perform public._bot_say(new.room_id, b.user_id, txt);
  return new;
end $$;
drop trigger if exists bot_on_message on public.messages;
create trigger bot_on_message after insert on public.messages
  for each row execute function public._bot_on_message();

revoke all on function public._bot_say(uuid, uuid, text), public._bot_on_request(), public._bot_on_message() from public, anon, authenticated;
