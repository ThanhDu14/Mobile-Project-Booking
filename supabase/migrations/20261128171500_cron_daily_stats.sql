-- 00:15 Asia/Ho_Chi_Minh. The worker computes the previous local day.
create extension if not exists pg_cron with schema pg_catalog;
create extension if not exists pg_net with schema extensions;
select cron.unschedule(jobid) from cron.job where jobname = 'daily-stats';
select cron.schedule('daily-stats', '15 17 * * *', $$
  select net.http_post(
    url := coalesce((select decrypted_secret from vault.decrypted_secrets where name = 'project_url'), '') || '/functions/v1/daily-stats',
    headers := jsonb_build_object('Content-Type', 'application/json', 'x-cron-secret', coalesce((select decrypted_secret from vault.decrypted_secrets where name = 'cron_secret'), '')),
    body := '{}'::jsonb, timeout_milliseconds := 110000
  );
$$);
