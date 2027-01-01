-- Run via psql against the local Docker database. Set bridge_url, cron_secret
-- and schedule using psql variables. Use '15 17 * * *' for the normal schedule.
\set ON_ERROR_STOP on

select (:'bridge_url' ~ '^http://host\.docker\.internal:[0-9]+$'
    and length(:'cron_secret') > 0
    and exists (select 1 from cron.job where jobname = 'daily-stats')) as ready \gset
\if :ready
begin;

select vault.create_secret(:'bridge_url', 'daily_stats_local_url')
where not exists (select 1 from vault.secrets where name = 'daily_stats_local_url');
select vault.update_secret(id, :'bridge_url') from vault.secrets where name = 'daily_stats_local_url';

select vault.create_secret(:'cron_secret', 'daily_stats_local_secret')
where not exists (select 1 from vault.secrets where name = 'daily_stats_local_secret');
select vault.update_secret(id, :'cron_secret') from vault.secrets where name = 'daily_stats_local_secret';

select cron.alter_job(
  jobid, schedule := :'schedule', active := true,
  command := replace(replace(command, '''project_url''', '''daily_stats_local_url'''),
                     '''cron_secret''', '''daily_stats_local_secret''')
)
from cron.job where jobname = 'daily-stats';

commit;
select jobid, jobname, schedule, active from cron.job where jobname = 'daily-stats';
\else
do $$ begin
  raise exception 'Expected the migrated daily-stats job, a Docker host URL and a local cron secret';
end $$;
\endif
