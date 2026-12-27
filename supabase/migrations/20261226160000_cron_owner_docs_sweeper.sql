-- 03:10 in Vietnam. Credentials are resolved at runtime from the existing Vault entries.
create extension if not exists pg_cron with schema pg_catalog;
create extension if not exists pg_net with schema extensions;

select cron.unschedule(jobid) from cron.job where jobname = 'owner-docs-sweeper';
select cron.schedule('owner-docs-sweeper', '10 20 * * *', $$
  select net.http_post(
    url := rtrim(config.project_url, '/') || '/functions/v1/owner-docs-sweeper',
    headers := jsonb_build_object('Content-Type', 'application/json', 'x-cron-secret', config.cron_secret),
    body := '{}'::jsonb, timeout_milliseconds := 110000
  )
  from (
    select
      (select decrypted_secret from vault.decrypted_secrets where name = 'project_url') as project_url,
      (select decrypted_secret from vault.decrypted_secrets where name = 'cron_secret') as cron_secret
  ) config
  where nullif(config.project_url, '') is not null and nullif(config.cron_secret, '') is not null;
$$);
