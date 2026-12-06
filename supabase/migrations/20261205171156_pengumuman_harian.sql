-- Daily announcement for Tabungan Pintar (Android): pg_cron calls the Edge Function kirim-pengumuman,
-- which sends an FCM HTTP v1 data message to the topic "pengumuman" (Teori 11, "Cara 2").
--
-- Every day at 05:00 UTC = 12:00 WIB. No secret or URL is written here: both come from Supabase Vault,
-- created by hand once per project (see android/README.md):
--   project_url        the project's API URL
--   pengumuman_secret  random value; the same value is the Edge Function secret PENGUMUMAN_SECRET
-- To change the time or the text, add a new migration that calls cron.schedule again with the same job
-- name (it replaces the job), or cron.unschedule('pengumuman-harian') to stop the announcements.

create extension if not exists pg_net with schema extensions;
create extension if not exists pg_cron;

select cron.schedule(
    'pengumuman-harian',
    '0 5 * * *',
    $job$
    select net.http_post(
        url := (select decrypted_secret from vault.decrypted_secrets where name = 'project_url')
            || '/functions/v1/kirim-pengumuman',
        headers := jsonb_build_object(
            'Content-Type', 'application/json',
            'x-pengumuman-secret',
            (select decrypted_secret from vault.decrypted_secrets where name = 'pengumuman_secret')
        ),
        body := jsonb_build_object(
            'judul', 'Piggy bank merindukanmu! T__T',
            'isi', 'Celenganmu kangen diketuk. Yuk main sebentar!',
            'tab', 'main'
        ),
        timeout_milliseconds := 10000
    );
    $job$
);
