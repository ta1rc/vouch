-- Initial schema: profiles, circles, goals, check-ins, reactions, nudges.
-- Every table is protected by row level security. Clients never see data
-- from circles they do not belong to.

create extension if not exists pgcrypto;

-- ---------------------------------------------------------------------------
-- Profiles
-- ---------------------------------------------------------------------------

create table public.profiles (
  id            uuid primary key references auth.users (id) on delete cascade,
  display_name  text not null default '' check (char_length(display_name) <= 40),
  avatar_path   text,
  created_at    timestamptz not null default now()
);

-- Create an empty profile for every new auth user.
create function public.handle_new_user()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
begin
  insert into public.profiles (id) values (new.id);
  return new;
end;
$$;

create trigger on_auth_user_created
  after insert on auth.users
  for each row execute function public.handle_new_user();

-- ---------------------------------------------------------------------------
-- Circles
-- ---------------------------------------------------------------------------

create table public.circles (
  id           uuid primary key default gen_random_uuid(),
  name         text not null check (char_length(name) between 1 and 40),
  invite_code  text not null unique,
  created_by   uuid not null references public.profiles (id) on delete cascade,
  created_at   timestamptz not null default now()
);

create table public.circle_members (
  circle_id  uuid not null references public.circles (id) on delete cascade,
  user_id    uuid not null references public.profiles (id) on delete cascade,
  role       text not null default 'member' check (role in ('owner', 'member')),
  joined_at  timestamptz not null default now(),
  primary key (circle_id, user_id)
);

create index circle_members_user_idx on public.circle_members (user_id);

-- Membership check used by policies. Security definer avoids recursive RLS.
create function public.is_circle_member(target uuid)
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
  select exists (
    select 1 from public.circle_members
    where circle_id = target and user_id = (select auth.uid())
  );
$$;

create function public.shares_circle_with(other uuid)
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
  select exists (
    select 1
    from public.circle_members mine
    join public.circle_members theirs on theirs.circle_id = mine.circle_id
    where mine.user_id = (select auth.uid()) and theirs.user_id = other
  );
$$;

-- Circles are small by design.
create function public.enforce_circle_size()
returns trigger
language plpgsql
set search_path = ''
as $$
begin
  if (select count(*) from public.circle_members where circle_id = new.circle_id) >= 15 then
    raise exception 'circle_full' using errcode = 'P0001';
  end if;
  return new;
end;
$$;

create trigger circle_size_limit
  before insert on public.circle_members
  for each row execute function public.enforce_circle_size();

-- Unambiguous invite codes (no 0/O, 1/I/L).
create function public.generate_invite_code()
returns text
language plpgsql
set search_path = ''
as $$
declare
  alphabet constant text := 'ABCDEFGHJKMNPQRSTUVWXYZ23456789';
  code text;
begin
  loop
    code := '';
    for i in 1..6 loop
      code := code || substr(alphabet, 1 + floor(random() * length(alphabet))::int, 1);
    end loop;
    exit when not exists (select 1 from public.circles where invite_code = code);
  end loop;
  return code;
end;
$$;

create function public.create_circle(circle_name text)
returns public.circles
language plpgsql
security definer
set search_path = ''
as $$
declare
  created public.circles;
begin
  if (select auth.uid()) is null then
    raise exception 'not_authenticated' using errcode = '42501';
  end if;

  insert into public.circles (name, invite_code, created_by)
  values (trim(circle_name), public.generate_invite_code(), (select auth.uid()))
  returning * into created;

  insert into public.circle_members (circle_id, user_id, role)
  values (created.id, (select auth.uid()), 'owner');

  return created;
end;
$$;

create function public.join_circle(code text)
returns public.circles
language plpgsql
security definer
set search_path = ''
as $$
declare
  target public.circles;
begin
  if (select auth.uid()) is null then
    raise exception 'not_authenticated' using errcode = '42501';
  end if;

  select * into target from public.circles where invite_code = upper(trim(code));
  if target.id is null then
    raise exception 'invalid_code' using errcode = 'P0002';
  end if;

  insert into public.circle_members (circle_id, user_id)
  values (target.id, (select auth.uid()))
  on conflict do nothing;

  return target;
end;
$$;

-- ---------------------------------------------------------------------------
-- Goals
-- ---------------------------------------------------------------------------

create table public.goals (
  id              uuid primary key default gen_random_uuid(),
  user_id         uuid not null references public.profiles (id) on delete cascade,
  circle_id       uuid not null references public.circles (id) on delete cascade,
  title           text not null check (char_length(title) between 1 and 60),
  category        text not null check (category in
                    ('run', 'gym', 'read', 'mind', 'study', 'sleep', 'food', 'other')),
  cadence         text not null check (cadence in ('daily', 'weekly', 'overall')),
  times_per_week  smallint check (times_per_week between 1 and 7),
  window_start    smallint check (window_start between 0 and 1439),
  window_end      smallint check (window_end between 1 and 1440),
  timezone        text not null default 'Asia/Kolkata',
  target_date     date,
  archived_at     timestamptz,
  created_at      timestamptz not null default now(),
  constraint window_pair check ((window_start is null) = (window_end is null)),
  constraint window_order check (window_start is null or window_start < window_end),
  constraint weekly_needs_count check (cadence <> 'weekly' or times_per_week is not null)
);

create index goals_circle_idx on public.goals (circle_id) where archived_at is null;
create index goals_user_idx on public.goals (user_id) where archived_at is null;

-- ---------------------------------------------------------------------------
-- Check-ins (raw photo proof)
-- ---------------------------------------------------------------------------

create table public.check_ins (
  id           uuid primary key default gen_random_uuid(),
  goal_id      uuid not null references public.goals (id) on delete cascade,
  user_id      uuid not null references public.profiles (id) on delete cascade,
  circle_id    uuid not null references public.circles (id) on delete cascade,
  photo_path   text not null,
  note         text check (char_length(note) <= 140),
  captured_at  timestamptz not null default now(),
  local_day    date not null,
  unique (goal_id, local_day)
);

create index check_ins_circle_day_idx on public.check_ins (circle_id, local_day desc);

-- Server is the only source of truth for time. The client cannot backdate a
-- proof or post outside the goal's window.
create function public.validate_check_in()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
declare
  g public.goals;
  local_now timestamp;
  minute_of_day int;
begin
  select * into g from public.goals where id = new.goal_id;

  if g.id is null or g.user_id <> (select auth.uid()) or g.archived_at is not null then
    raise exception 'goal_not_found' using errcode = 'P0002';
  end if;

  local_now := now() at time zone g.timezone;
  minute_of_day := extract(hour from local_now)::int * 60 + extract(minute from local_now)::int;

  if g.window_start is not null
     and (minute_of_day < g.window_start or minute_of_day >= g.window_end) then
    raise exception 'outside_window' using errcode = 'P0001';
  end if;

  if new.photo_path not like g.circle_id::text || '/' || g.user_id::text || '/%' then
    raise exception 'invalid_photo_path' using errcode = 'P0001';
  end if;

  new.user_id := g.user_id;
  new.circle_id := g.circle_id;
  new.captured_at := now();
  new.local_day := local_now::date;
  return new;
end;
$$;

create trigger check_in_validation
  before insert on public.check_ins
  for each row execute function public.validate_check_in();

-- ---------------------------------------------------------------------------
-- Reactions and nudges
-- ---------------------------------------------------------------------------

create table public.reactions (
  check_in_id  uuid not null references public.check_ins (id) on delete cascade,
  user_id      uuid not null references public.profiles (id) on delete cascade,
  kind         text not null check (kind in ('respect', 'seen', 'keep_going')),
  created_at   timestamptz not null default now(),
  primary key (check_in_id, user_id)
);

create table public.nudges (
  id          uuid primary key default gen_random_uuid(),
  circle_id   uuid not null references public.circles (id) on delete cascade,
  from_user   uuid not null references public.profiles (id) on delete cascade,
  to_user     uuid not null references public.profiles (id) on delete cascade,
  created_at  timestamptz not null default now(),
  check (from_user <> to_user)
);

create index nudges_to_user_idx on public.nudges (to_user, created_at desc);

-- Nudges stay meaningful: one per friend per day, five per sender per day.
create function public.limit_nudges()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
begin
  if exists (
    select 1 from public.nudges
    where from_user = new.from_user and to_user = new.to_user
      and created_at > now() - interval '20 hours'
  ) then
    raise exception 'already_nudged' using errcode = 'P0001';
  end if;

  if (select count(*) from public.nudges
      where from_user = new.from_user and created_at > now() - interval '24 hours') >= 5 then
    raise exception 'nudge_limit' using errcode = 'P0001';
  end if;

  return new;
end;
$$;

create trigger nudge_limits
  before insert on public.nudges
  for each row execute function public.limit_nudges();

-- ---------------------------------------------------------------------------
-- Account deletion (required by App Store guideline 5.1.1(v))
-- ---------------------------------------------------------------------------

create function public.delete_my_account()
returns void
language plpgsql
security definer
set search_path = ''
as $$
begin
  delete from auth.users where id = (select auth.uid());
end;
$$;

-- ---------------------------------------------------------------------------
-- Row level security
-- ---------------------------------------------------------------------------

alter table public.profiles       enable row level security;
alter table public.circles        enable row level security;
alter table public.circle_members enable row level security;
alter table public.goals          enable row level security;
alter table public.check_ins      enable row level security;
alter table public.reactions      enable row level security;
alter table public.nudges         enable row level security;

create policy "Read own and circle-mates' profiles" on public.profiles
  for select to authenticated
  using (id = (select auth.uid()) or public.shares_circle_with(id));

create policy "Update own profile" on public.profiles
  for update to authenticated
  using (id = (select auth.uid()))
  with check (id = (select auth.uid()));

create policy "Members read their circles" on public.circles
  for select to authenticated
  using (public.is_circle_member(id));

create policy "Owners rename circles" on public.circles
  for update to authenticated
  using (created_by = (select auth.uid()))
  with check (created_by = (select auth.uid()));

create policy "Members read membership" on public.circle_members
  for select to authenticated
  using (public.is_circle_member(circle_id));

create policy "Members leave circles" on public.circle_members
  for delete to authenticated
  using (user_id = (select auth.uid()));

create policy "Members read circle goals" on public.goals
  for select to authenticated
  using (public.is_circle_member(circle_id));

create policy "Create own goals in own circles" on public.goals
  for insert to authenticated
  with check (user_id = (select auth.uid()) and public.is_circle_member(circle_id));

create policy "Edit own goals" on public.goals
  for update to authenticated
  using (user_id = (select auth.uid()))
  with check (user_id = (select auth.uid()) and public.is_circle_member(circle_id));

create policy "Delete own goals" on public.goals
  for delete to authenticated
  using (user_id = (select auth.uid()));

create policy "Members read circle check-ins" on public.check_ins
  for select to authenticated
  using (public.is_circle_member(circle_id));

create policy "Create own check-ins" on public.check_ins
  for insert to authenticated
  with check (user_id = (select auth.uid()) and public.is_circle_member(circle_id));

create policy "Delete own check-ins" on public.check_ins
  for delete to authenticated
  using (user_id = (select auth.uid()));

create policy "Members read reactions" on public.reactions
  for select to authenticated
  using (exists (
    select 1 from public.check_ins c
    where c.id = check_in_id and public.is_circle_member(c.circle_id)
  ));

create policy "React to circle check-ins" on public.reactions
  for insert to authenticated
  with check (user_id = (select auth.uid()) and exists (
    select 1 from public.check_ins c
    where c.id = check_in_id and public.is_circle_member(c.circle_id)
  ));

create policy "Change own reaction" on public.reactions
  for update to authenticated
  using (user_id = (select auth.uid()))
  with check (user_id = (select auth.uid()));

create policy "Remove own reaction" on public.reactions
  for delete to authenticated
  using (user_id = (select auth.uid()));

create policy "See nudges sent or received" on public.nudges
  for select to authenticated
  using (from_user = (select auth.uid()) or to_user = (select auth.uid()));

create policy "Nudge circle-mates" on public.nudges
  for insert to authenticated
  with check (
    from_user = (select auth.uid())
    and public.is_circle_member(circle_id)
    and exists (
      select 1 from public.circle_members m
      where m.circle_id = nudges.circle_id and m.user_id = nudges.to_user
    )
  );

-- Functions are callable only by signed-in users.
revoke execute on function public.create_circle(text) from public, anon;
revoke execute on function public.join_circle(text) from public, anon;
revoke execute on function public.delete_my_account() from public, anon;
grant execute on function public.create_circle(text) to authenticated;
grant execute on function public.join_circle(text) to authenticated;
grant execute on function public.delete_my_account() to authenticated;

-- ---------------------------------------------------------------------------
-- Storage: private bucket for proof photos, laid out as
-- proofs/{circle_id}/{user_id}/{uuid}.jpg
-- ---------------------------------------------------------------------------

insert into storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
values ('proofs', 'proofs', false, 5242880, array['image/jpeg'])
on conflict (id) do nothing;

create policy "Upload own proofs to own circles" on storage.objects
  for insert to authenticated
  with check (
    bucket_id = 'proofs'
    and (storage.foldername(name))[2] = (select auth.uid())::text
    and public.is_circle_member(((storage.foldername(name))[1])::uuid)
  );

create policy "Members view circle proofs" on storage.objects
  for select to authenticated
  using (
    bucket_id = 'proofs'
    and public.is_circle_member(((storage.foldername(name))[1])::uuid)
  );

create policy "Delete own proofs" on storage.objects
  for delete to authenticated
  using (
    bucket_id = 'proofs'
    and (storage.foldername(name))[2] = (select auth.uid())::text
  );
