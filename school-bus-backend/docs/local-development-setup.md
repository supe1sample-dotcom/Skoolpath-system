# Verified local development setup

Verified during Step 2 on 11 December 2026. This guide supersedes the older setup/schema documents where they describe only one migration or three tables. The source has 19 migrations and the two project databases have 29 application tables plus `schema_migrations`.

## Installed tools and locations

| Component | Verified version | Location |
| --- | --- | --- |
| Standalone Node.js | 24.22.3 | `C:\Users\HP\AppData\Local\SchoolBusTools\node-v24.22.3-win-x64\node.exe` |
| npm | 11.19.1 | Same directory, `npm.cmd` |
| PostgreSQL server and CLI | 17.12, x64 | `C:\Users\HP\AppData\Local\SchoolBusTools\PostgreSQL-17\pgsql\bin` |
| Existing pgAdmin | 9.20 | `C:\Users\HP\AppData\Local\Programs\pgAdmin 4` |
| Backend | 0.1.0 | `D:\bus\system files\school-bus-backend` |

These installations existed before Step 2 and were recovered, not replaced. The existing EDB PostgreSQL archive matched the official SHA-256 checksum. The two standalone tool directories were added to the user's PATH. Open a new terminal to inherit it. No Codex runtime files were modified. `npm.cmd` avoids the blocked PowerShell npm shim.

Installed project dependencies remain dotenv 16.6.1, Express 5.3.0, pg 8.23.1 and node-pg-migrate 8.0.4. No dependency installation, version update or lockfile change was necessary. The project uses its custom migration runner, not node-pg-migrate.

## PostgreSQL configuration

Data directory: `C:\Users\HP\AppData\Local\SchoolBusTools\pgdata`.

Configuration: `postgresql.conf` and `pg_hba.conf` in that directory. PostgreSQL listens on `127.0.0.1:5432` only. Authentication is SCRAM-SHA-256; no trust entries or network firewall openings were introduced.

Active settings: shared_buffers=128MB, work_mem=2MB, maintenance_work_mem=32MB, max_connections=20. fsync, full_page_writes and autovacuum remain on. The connection and working-memory limits were lowered because this dedicated development laptop has approximately 4 GB RAM and little free memory.

Windows service: `SkoolPathPostgreSQL17`. Verified running on 12 December 2026 with automatic startup. The service uses `NT AUTHORITY\LocalService`, automatic startup, this same data directory, and explicit loopback startup arguments. It does not configure automatic backend startup.

Administrator registration command, only if this named service does not already exist:

```powershell
powershell.exe -NoProfile -ExecutionPolicy RemoteSigned -File "D:\bus\archives\setup\step-02\register-postgresql-service.ps1"
```

Run it in an administrator PowerShell. RemoteSigned is scoped to that child process; no persistent execution-policy change is required. Do not register a duplicate service. Once registered, use `Get-Service SkoolPathPostgreSQL17`; service start/stop requires administrator rights. Before service registration, the recovered cluster can be started by HP with:

```powershell
& 'C:\Users\HP\AppData\Local\SchoolBusTools\PostgreSQL-17\pgsql\bin\pg_ctl.exe' start -D 'C:\Users\HP\AppData\Local\SchoolBusTools\pgdata' -l 'C:\Users\HP\AppData\Local\SchoolBusTools\postgres-step02.log' -w
```

Do not run this user-process start command while the service is running. Do not initialize or replace the existing data directory.

## Databases and privileges

| Database | Purpose | Owner | Migrations |
| --- | --- | --- | --- |
| school_bus_tracking | Main development data; existing rows preserved | school_bus_owner | 19 |
| school_bus_tracking_test | Isolated integration tests and fictional fixtures | school_bus_owner | 19 |
| school_bus_restore_main_step02_20261211 | Retained pre-change main restore verification | school_bus_owner | 16 |
| school_bus_restore_test_step02_20261211 | Retained pre-change test restore verification | school_bus_owner | 19 |

`postgres` is used only for cluster administration and complete backups/restores. `school_bus_owner` owns the schema and runs migrations. `school_bus_app` runs the backend and school-scoped synthetic fixtures. The owner and app roles are not superusers and have no CREATEDB, CREATEROLE or BYPASSRLS. The app has no owner-role membership or permission to create objects in public.

All 27 application tables other than global schools/users have RLS enabled. FORCE RLS is enabled on 26 of those; auth_sessions deliberately permits its owner-run SECURITY DEFINER session lookup. PUBLIC cannot execute that lookup, its search path is fixed, and it returns only session/user/school identifiers. Global identity columns include the credential hash needed for trusted backend login; these database credentials must never be handed to a frontend.

School context is transaction-local and supplied by the authenticated backend. Tests verify missing context, cross-school reads/writes, composite foreign keys, and reused pooled connections after commit and rollback. The runtime role is a trusted server credential; RLS is not a substitute for API authentication.

## Environment and normal commands

`.env` holds runtime settings; `.env.owner` holds separate migration-owner credentials. These files and the existing local credential files have restricted ACLs. Do not print or commit them.

Required runtime names: DB_HOST, DB_PORT, DB_NAME, DB_USER, DB_PASSWORD. Configured optional names: NODE_ENV, HOST, PORT, DB_POOL_MAX, APP_TIMEZONE, PG_DUMP_PATH. Owner configuration uses DB_HOST, DB_PORT, DB_USER, DB_PASSWORD; the existing scripts also support DB_OWNER_HOST, DB_OWNER_PORT, DB_OWNER_USER and DB_OWNER_PASSWORD overrides.

Runtime values: NODE_ENV=development, HOST=0.0.0.0, PORT=3000, DB_HOST=127.0.0.1, DB_PORT=5432, DB_NAME=school_bus_tracking, DB_USER=school_bus_app, DB_POOL_MAX=5. HOST is actually consumed by server.js. APP_TIMEZONE=Asia/Kolkata is present but is not read by the JavaScript implementation; PostgreSQL retains its existing Asia/Calcutta timezone and timestamp columns remain timezone-aware.

From a new normal terminal:

```powershell
Set-Location 'D:\bus\system files\school-bus-backend'
node --version
npm.cmd --version
where.exe node
where.exe npm
npm.cmd run db:check
npm.cmd start
```

Stop a foreground backend with Ctrl+C; answer Y if Windows asks to terminate the npm batch job. server.js handles SIGINT/SIGTERM and closes its HTTP server and database pool. The backend left running by Codex is tracked in this chat; ask Codex to stop that process rather than terminating unrelated Node processes. No backend automatic startup is configured.

## Migrations and tests

Review pending SQL and take a verified backup before migrating an existing database. Test first:

```powershell
Set-Location 'D:\bus\system files\school-bus-backend'
npm.cmd run db:migrate:test
$env:DB_NAME = 'school_bus_tracking_test'
npm.cmd test
Remove-Item Env:\DB_NAME
npm.cmd run db:migrate
```

The test runner forces the test database and helpers reject any other database name. Tests run serially to avoid competing mutations to shared fictional bus fixtures and to limit memory/connection use. The API-flow suite runs before the additional foundation suite. Tests intentionally change synthetic test passwords and add synthetic trips/events/sessions; they do not target main data. The final suite contains 17 tests, all passing with no skips. Additional Step 2 API smoke verification is available through:

```powershell
& 'C:\Users\HP\AppData\Local\SchoolBusTools\node-v24.22.3-win-x64\node.exe' 'D:\bus\archives\setup\step-02\api-smoke.mjs'
```

That script also mutates only synthetic test data and emits redacted results. Do not interpret test-account passwords as durable login credentials. The migration runner uses an advisory lock, SHA-256 checksums and per-file transactions. Never alter an applied SQL file to resolve a checksum error. Main's second migration run correctly reported all 19 already applied.

## Backups and verified restore procedure

Backups are protected under `D:\bus\system files\school-bus-backend\backups`. The schema owner cannot read all FORCE-RLS tables for a full dump. Use the verified administrative wrapper, which invokes the existing `npm.cmd run db:backup` utility with temporary process-only owner overrides and restores the environment afterward:

```powershell
powershell.exe -NoProfile -ExecutionPolicy RemoteSigned -File 'D:\bus\archives\setup\step-02\backup-main.ps1'
```

It uses the existing protected local administrative credential, never prints it, and verifies the new custom archive using pg_restore --list. Do not run bare npm.cmd run db:backup with the non-bypass owner and assume a complete backup. The existing utility uses --no-owner/--no-acl; for that utility's archive, restore with --role=school_bus_owner into a new database. The two initial Step 2 administrative dumps preserve ownership and ACLs.

Example restore of the initial main backup into a **new** disposable target (choose another name if it exists). PostgreSQL prompts for the administrative password; do not put it in command arguments:

```powershell
$pgBin = 'C:\Users\HP\AppData\Local\SchoolBusTools\PostgreSQL-17\pgsql\bin'
& "$pgBin\createdb.exe" -h 127.0.0.1 -U postgres -O school_bus_owner school_bus_restore_review
if ($LASTEXITCODE -ne 0) { throw 'Do not restore: target creation failed' }
& "$pgBin\pg_restore.exe" -h 127.0.0.1 -U postgres --exit-on-error --dbname school_bus_restore_review 'D:\bus\system files\school-bus-backend\backups\school_bus_tracking_step02_20261211-154500.dump'
if ($LASTEXITCODE -ne 0) { throw 'Restore failed' }
& "$pgBin\psql.exe" -X -h 127.0.0.1 -U postgres -d school_bus_restore_review -c "SELECT count(*) FROM schema_migrations;"
```

Both initial backups were actually restored to their separately named verification databases. Main's pre-change restore matched all source table row counts and content digests. After the three pending main migrations, all main application-table contents still matched. Retained restore databases are not application targets and have not been deleted.

## Health and evidence

```powershell
Invoke-WebRequest 'http://127.0.0.1:3000/health'
Invoke-WebRequest 'http://127.0.0.1:3000/health/database'
```

Both return HTTP 200. Bodies are `{"status":"ok","server":"running"}` and `{"status":"ok","database":"connected"}` respectively. Database health executes a real SELECT 1. Both remained successful after controlled backend and PostgreSQL restarts.

Evidence files, redacted API responses, test logs, schema inventories and operational scripts are under `D:\bus\archives\setup\step-02`. Source/config recovery is `D:\bus\recovery\step-02-20261211-154500`; it contains 47 hash-verified original backend files and hashes of all 287 unchanged application files. It is not a database backup.

## Limitations

Step 2 established the localhost foundation; the Step 3 section below supersedes its networking state. No app integration, production deployment, HTTPS, push delivery, new ETA work or automatic backend startup was performed. Sleep and lid settings are unchanged. RAM remains constrained. Existing authentication uses scrypt; changing it to the permanent project's preferred Argon2id/bcrypt is outside this foundation task. Existing broader authorization/SSE review items from Step 1 are not certified by these foundation tests. Historical documents remain available but can be outdated.

Windows service registration succeeded through the administrator shell using process-scoped RemoteSigned; no global execution policy was changed. On 12 December, SkoolPathPostgreSQL17 was verified Running, startup mode Auto, account NT AUTHORITY\LocalService. Both health endpoints remained HTTP 200 and main data remained unchanged. See `D:\bus\archives\setup\step-02\final-runtime-status.json` for the latest verified state.

## Safe recovery

Stop only this backend using Ctrl+C in its npm terminal (or ask Codex to stop its tracked process). Preserve a new database backup before any rollback. Do not drop, truncate, overwrite or reinitialize either existing project database.

To restore the two modified existing backend files after stopping the backend:

```powershell
$recovery = 'D:\bus\recovery\step-02-20261211-154500'
Copy-Item -LiteralPath "$recovery\backend\.env" -Destination 'D:\bus\system files\school-bus-backend\.env' -Force
Copy-Item -LiteralPath "$recovery\backend\database\scripts\run-tests.js" -Destination 'D:\bus\system files\school-bus-backend\database\scripts\run-tests.js' -Force
```

The additional test and documentation can be retained without affecting the runtime. If reverting the test runner, remember that its older parallel mode can make the new shared-fixture tests conflict; retain the serial runner unless a full source rollback is intended.

To revert PostgreSQL settings, first stop this dedicated cluster with the service's Stop-Service command if registered, or `pg_ctl.exe stop -D 'C:\Users\HP\AppData\Local\SchoolBusTools\pgdata' -m fast -w` if still user-managed. Copy the saved `postgresql.conf` from the recovery root back to the data directory, then restart through the same mechanism. Retain loopback startup arguments. The old settings use 100 connections and larger working-memory allowances, so restoring them is not recommended on this laptop.

To restore the prior user PATH exactly:

```powershell
$oldPath = (Get-Content -LiteralPath 'D:\bus\recovery\step-02-20261211-154500\user-path.txt' -Raw).TrimEnd("`r","`n")
[Environment]::SetEnvironmentVariable('Path', $oldPath, 'User')
```

Keep the tightened credential and backup ACLs unless there is a specific need to restore them; their original ACL records are in `secret-acls.xml`, `backups-acl.xml` and `schoolbustools-acl.xml` in the recovery directory. No existing software was replaced. Newly downloaded but unused archives under setup can be retained; the incomplete PostgreSQL download must not be used for installation.

Migrations 017-019 are forward changes with no down runner. Database rollback means restoring the protected pre-change archive into a new database and reviewing it, then deliberately choosing a configuration target; it must never mean restoring over main. The two verified pre-change restore databases are already retained for review. If the Windows service was subsequently installed and must be removed, stop that named service in an administrator terminal and use the existing `pg_ctl.exe unregister -N SkoolPathPostgreSQL17`; this removes service registration only, not the cluster. Do not remove LocalService ACLs while that service is in use.

## Step 3: local Wi-Fi connectivity (completed, 12 December 2026)

Current Wi-Fi: 192.168.29.55/24, gateway 192.168.29.1, Private profile. Backend listens at 0.0.0.0:3000 with the verified restricted firewall rule. PostgreSQL remains 127.0.0.1:5432. HOST support already exists; HOST was changed to 0.0.0.0 after the dedicated restricted firewall rule was verified. Preserve PORT=3000, DB_HOST=127.0.0.1 and DB_PORT=5432. Credentials remain unchanged.

Completed administrator action (do not rerun while the named rule exists):

```powershell
powershell.exe -NoProfile -ExecutionPolicy RemoteSigned -File "D:\bus\archives\setup\step-03\enable-firewall.ps1"
```

The user ran the script successfully; effective settings were verified from the exported evidence. Firewall rule: SkoolPath Backend - Local WiFi TCP 3000; inbound TCP 3000; Private; remote 192.168.29.0/24; Wi-Fi interface; standalone Node executable; edge traversal blocked. Broader existing rules must be reviewed rather than automatically modified.

Obtain current address and profile:

```powershell
Get-NetIPAddress -InterfaceAlias 'Wi-Fi' -AddressFamily IPv4 | Select-Object IPAddress,PrefixLength
Get-NetConnectionProfile -InterfaceAlias 'Wi-Fi'
```

DHCP may change the address. Future apps must use configurable backend URLs. API is http://192.168.29.55:3000/api/v1. Connect a physical phone to the same trusted Wi-Fi and open http://192.168.29.55:3000/health and http://192.168.29.55:3000/health/database; report both results. Both URLs return HTTP 200 on the laptop; the user confirmed both expected results on a physical smartphone. Local HTTP is for synthetic data only.

Start with npm.cmd start from the backend directory, or use the standalone node.exe with src/server.js. Stop foreground runs with Ctrl+C. For the detached process, identify the TCP 3000 listener PID, verify its executable/command line and stop only that PID; exact commands appear in the Step 3 report. Do not launch another copy while port 3000 is occupied.

Tests: 18 passed, zero failed/skipped, isolated test database. Missing/invalid bearer tokens return 401; localhost health endpoints return 200. Detailed database errors are now sanitized in ordinary API and sync responses. Applications remain unchanged. Firewall verification passed; the user confirmed both smartphone endpoints worked. Five LAN stability samples passed over approximately 71.5 seconds with no errors or significant memory growth. Backend memory was about 42–47 MiB; PostgreSQL about 21–22 MiB. Evidence: D:\bus\archives\setup\step-03. Recovery: D:\bus\recovery\step-03-20261212-021719. See step-03-completion-report.md for acceptance status, limitations and exact rollback commands. No migrations or main-data changes were performed.
