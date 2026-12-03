-- Run once after both Feature 100 functions, Firestore indexes and the authenticated FCM config check are ready.
-- Store the public cutoff in the schedule while continuing to resolve the URL and credential from Vault.
with cutoff as (
  select to_char(statement_timestamp() at time zone 'UTC', 'YYYY-MM-DD"T"HH24:MI:SS.MS"Z"') as stamp
), paused as (
  select jobid, jobname
  from cron.job
  where jobname in ('notification-delivery', 'booking-reminders') and not active
    and command like '%/functions/v1/' || jobname || '%'
    and command like '%x-cron-secret%' and command like '%vault.decrypted_secrets%'
)
select jobname, stamp as push_not_before_utc, cron.alter_job(jobid, active := true, command := format($schedule$
  select net.http_post(
    url := (select decrypted_secret from vault.decrypted_secrets where name = 'project_url') || %L,
    headers := jsonb_build_object(
      'Content-Type', 'application/json',
      'x-cron-secret', (select decrypted_secret from vault.decrypted_secrets where name = 'cron_secret'),
      'x-notification-push-not-before', %L
    ),
    body := '{}'::jsonb,
    timeout_milliseconds := 110000
  );
$schedule$, '/functions/v1/' || jobname, stamp)) as updated
from paused cross join cutoff
where (select count(*) from paused) = 2
order by jobname;
