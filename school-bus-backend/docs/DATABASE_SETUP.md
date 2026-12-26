# Database setup

This project is the local PostgreSQL backend for the School Bus Tracking System. The intended architecture is one backend and one shared database for the Bus App, Parent App, Fleet Manager App, and School Dashboard. This document describes the files currently present. It is not a completion certificate.

## Current files and prerequisites

The backend uses Node.js, Express, `pg`, and `dotenv`. `node-pg-migrate` appears in `package.json`, but no migration command is configured there. The repository contains `database/migrations/001_foundations.sql`, `database/scripts/check.js`, and two health endpoints. Install dependencies with `npm install` in the backend directory if they are absent.

PostgreSQL must be available locally. Create development and test databases and database roles before connecting. Names used during this project's earlier setup were `school_bus_tracking`, `school_bus_tracking_test`, `school_bus_owner`, and `school_bus_app`. Check the actual PostgreSQL catalog before assuming these exist. Use the owner role for schema changes and the app role for application connections. Keep PostgreSQL bound to localhost.

The connection module reads `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, and `DB_PASSWORD` from the environment, with optional `DB_POOL_MAX`. Set these in a local `.env` file or process environment. Keep credentials out of version control. The HTTP server uses `PORT` or defaults to 3000 and listens on `127.0.0.1`.

## Existing commands

Run `npm run db:check` to query `current_database()` and `current_user` using the configured app connection. Run `npm start` to start the local HTTP server. `GET /health` reports process availability and `GET /health/database` executes `SELECT 1` against the configured database. Neither endpoint proves the 29-table schema or row-level isolation.

`npm test` is configured to run `tests/*.test.js`. Check that test files exist before using it as evidence of test coverage. The current migration is a plain SQL file. Apply it only after reviewing the target database and existing objects. It creates `pgcrypto`, `touch_updated_at()`, three tables, triggers, and one row-level security policy. It has no automatic rollback or migration ledger in the current files.

## Remaining setup work

Implement and apply the other 26 application tables, add migration tracking and repeatable commands, create fictional seed data, and test cross-school isolation, constraints, attendance, trips, GPS, and restore procedures. Record command output and target database names when verifying each step. See [DATABASE_SCHEMA.md](DATABASE_SCHEMA.md) and [BACKUP_RESTORE.md](BACKUP_RESTORE.md).
