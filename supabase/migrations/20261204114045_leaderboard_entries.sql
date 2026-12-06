-- Rekor Online for Tabungan Pintar Incremental (Android).
--
-- Run once in a NEW Supabase project, separate from FinderCampus: paste it into the SQL Editor, or use
-- the Supabase CLI (`supabase db push`). Setup steps: docs/android-online-leaderboard.md.
--
-- One row per account, holding a display name and a snapshot of the game's total earned. Anyone may
-- read the board; only the signed-in owner, with a confirmed email, may insert or change their row, and
-- only the owner may delete it. Emails stay in Supabase Auth and are never stored in this table.
-- Scores come from the app, so this is a casual board without anti-cheat.

create schema if not exists private;

create table public.leaderboard_entries (
    user_id      uuid        primary key references auth.users (id) on delete cascade,
    nickname     text        not null,
    total_earned bigint      not null,
    updated_at   timestamptz not null default now(),
    constraint leaderboard_nickname_length check (char_length(nickname) between 3 and 16),
    constraint leaderboard_nickname_trimmed check (nickname = btrim(nickname)),
    constraint leaderboard_nickname_printable check (nickname !~ '[[:cntrl:]]'),
    constraint leaderboard_total_earned_not_negative check (total_earned >= 0)
);

comment on table public.leaderboard_entries is
    'Rekor Online: one row per account (display name + total earned snapshot). Public read, owner write.';

-- Board order: highest total first; on a tie, whoever reached it earlier.
create index leaderboard_entries_rank_idx
    on public.leaderboard_entries (total_earned desc, updated_at asc);

-- updated_at always comes from the database clock, whatever the app sends.
create or replace function private.leaderboard_set_updated_at()
returns trigger
language plpgsql
set search_path = ''
as $$
begin
    new.updated_at := now();
    return new;
end;
$$;

create trigger leaderboard_entries_set_updated_at
    before insert or update on public.leaderboard_entries
    for each row execute function private.leaderboard_set_updated_at();

-- True when the calling account has confirmed its email. SECURITY DEFINER so it can read auth.users;
-- it lives in the private schema, which the Data API does not expose.
create or replace function private.is_email_confirmed()
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
    select exists (
        select 1
        from auth.users u
        where u.id = (select auth.uid())
          and u.email_confirmed_at is not null
    );
$$;

revoke all on function private.is_email_confirmed() from public;
grant usage on schema private to authenticated;
grant execute on function private.is_email_confirmed() to authenticated;

-- Row Level Security first, then table privileges for the Data API roles (granted explicitly because
-- newer projects no longer expose new tables automatically).
alter table public.leaderboard_entries enable row level security;

revoke all on table public.leaderboard_entries from anon, authenticated;
grant select on table public.leaderboard_entries to anon, authenticated;
grant insert, update, delete on table public.leaderboard_entries to authenticated;
grant all on table public.leaderboard_entries to service_role;

create policy "leaderboard: anyone can read"
    on public.leaderboard_entries
    for select
    to anon, authenticated
    using (true);

create policy "leaderboard: confirmed owner inserts own row"
    on public.leaderboard_entries
    for insert
    to authenticated
    with check ((select auth.uid()) = user_id and (select private.is_email_confirmed()));

create policy "leaderboard: confirmed owner updates own row"
    on public.leaderboard_entries
    for update
    to authenticated
    using ((select auth.uid()) = user_id)
    with check ((select auth.uid()) = user_id and (select private.is_email_confirmed()));

create policy "leaderboard: owner deletes own row"
    on public.leaderboard_entries
    for delete
    to authenticated
    using ((select auth.uid()) = user_id);
