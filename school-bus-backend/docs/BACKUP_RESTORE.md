# Backup and restore

Use the installed PostgreSQL utilities. Protect the archive and every restored copy as sensitive school data. Forced row-level security prevents the normal schema owner from dumping all records. Use an authorized local backup role with full read access for the backup process only. Keep application credentials and row policies unchanged.

## Create a snapshot

Choose an explicit file name and database. For example, from PowerShell in the backend directory:

```powershell
$env:PGHOST = '127.0.0.1'
$env:PGPORT = '5432'
$env:PGUSER = Read-Host 'Authorized backup role'
$backupFile = 'backups/school_bus_tracking_YYYYMMDD_HHMMSS.dump'
pg_dump --format=custom --file=$backupFile school_bus_tracking
if ($LASTEXITCODE -ne 0) { throw 'Incomplete backup' }
```

Replace the timestamp placeholder before running. PostgreSQL may prompt for the owner's password. Avoid putting passwords in command history. Check the command's exit code and confirm the file exists and has nonzero size. `pg_restore --list $backupFile` checks that the archive can be read, but is not a restore test.

## Verify by restoring into a separate database

Select a new, disposable database name and confirm it does not already exist. Create it with an administrative role, then restore the snapshot. Do not point the restore command at `school_bus_tracking` or `school_bus_tracking_test` without first reviewing their contents.

```powershell
createdb school_bus_restore_check
pg_restore --exit-on-error --no-owner --no-acl --dbname=school_bus_restore_check $backupFile
psql --dbname=school_bus_restore_check --command="SELECT table_name FROM information_schema.tables WHERE table_schema = 'public' ORDER BY table_name;"
```

Restrict connections to the verification database before loading records. The verification restore omits ownership and grants. Restore the original roles and grants separately for operational recovery. Compare the restored schema and row counts with the source at the time of backup. Exercise a representative query on the restored copy. If `school_bus_restore_check` already exists, choose another unused name. Retain the restored database until verification is complete and its removal has been explicitly authorized.

Record the backup file name, source database, PostgreSQL version, creation time, restore target, exit codes, table counts, and any errors. No restore is claimed as verified by this document.

## Migration 033

Both the forward and rollback updates fire the existing schools_updated trigger. Rollback restores display codes but leaves updated_at at the time of the rollback.

Back up the target first and verify restoration in isolation. Run the migration runner before deploying dashboard and API changes. Existing school labels gain 100 and the sch- prefix. The sequence stays in place. Templates alone may have a null route. Assign a school route before starting a session.

For rollback, stop writes and assign valid routes to every unassigned template through the dashboard. Back up again. Run the following as the migration owner in one transaction with stop-on-error enabled. A remaining draft causes the first ALTER to fail safely. Restore the previous API and web source together. Never rewind the sequence.

```sql
BEGIN;
ALTER TABLE trip_templates ALTER COLUMN route_id SET NOT NULL;
ALTER TABLE schools DROP CONSTRAINT school_display_format;
ALTER TABLE schools ALTER COLUMN display_code SET DEFAULT numeric_school_label(nextval('school_display_seq'));
UPDATE schools SET display_code = numeric_school_label(substr(display_code,5)::bigint - 100);
DELETE FROM schema_migrations WHERE filename = '033_school_codes_and_unassigned_templates.sql';
COMMIT;
```
