# School Bus Backend

Run `npm install` once, then configure `.env` for the application role and `.env.owner` for the separate owner role. The owner file uses `DB_HOST`, `DB_PORT`, `DB_USER`, and `DB_PASSWORD`. Commands select `school_bus_tracking` or `school_bus_tracking_test` themselves, regardless of any `DB_NAME` setting.

| Command | Purpose |
| --- | --- |
| `npm run db:migrate` | Apply numbered SQL migrations to the main database |
| `npm run db:migrate:test` | Apply numbered SQL migrations to the test database |
| `npm run db:seed` | Insert repeatable fictional foundation data into the main database |
| `npm run db:seed:test` | Insert the same data into the test database |
| `npm run db:backup` | Save a timestamped custom-format main database dump under `backups/` |
| `npm run db:check` | Check the application role connection |
| `npm start` | Start the HTTP server |

The migration runner records SHA-256 checksums in `schema_migrations`, runs each numbered SQL file in a transaction, and refuses changed applied files. Seeding covers fictional schools, users, students, buses, routes, stops and assignments. It requires migrations through `005_templates_and_assignments.sql`. Later trip and notification seed records remain to be added. The backup script requires `pg_dump` on PATH, or set `PG_DUMP_PATH` to its executable. To restore into a new, empty database, create that database separately and run `pg_restore --no-owner --no-acl --dbname=NEW_DATABASE backups/FILE.dump` with suitable owner credentials. Never restore over the main database without reviewing the target.
