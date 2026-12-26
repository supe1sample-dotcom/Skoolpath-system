# Data dictionary

This dictionary covers columns actually defined in `database/migrations/001_foundations.sql`. The other 26 requested tables have no SQL column definitions in the current repository. Add their columns here when their migrations are written.

## `schools`

| Column | Type | Current definition |
| --- | --- | --- |
| `id` | uuid | Primary key, defaults to `gen_random_uuid()` |
| `school_code` | text | Required, unique |
| `school_name` | text | Required, nonblank after trimming |
| `address` | text | Optional |
| `latitude` | numeric(9,6) | Optional, from -90 to 90 |
| `longitude` | numeric(9,6) | Optional, from -180 to 180 |
| `timezone` | text | Required, defaults to `Asia/Kolkata` |
| `is_active` | boolean | Required, defaults to true |
| `created_at` | timestamptz | Required, defaults to current time |
| `updated_at` | timestamptz | Required, defaults to current time, maintained on updates by trigger |

## `users`

| Column | Type | Current definition |
| --- | --- | --- |
| `id` | uuid | Primary key, defaults to `gen_random_uuid()` |
| `full_name` | text | Required |
| `phone_number` | text | Optional, unique |
| `email` | text | Optional, unique |
| `password_hash` | text | Optional, intended for a hash |
| `is_active` | boolean | Required, defaults to true |
| `last_login_at` | timestamptz | Optional |
| `created_at` | timestamptz | Required, defaults to current time |
| `updated_at` | timestamptz | Required, defaults to current time, maintained on updates by trigger |

## `school_memberships`

| Column | Type | Current definition |
| --- | --- | --- |
| `id` | uuid | Primary key, defaults to `gen_random_uuid()` |
| `school_id` | uuid | Required, references `schools.id` |
| `user_id` | uuid | Required, references `users.id` |
| `role` | text | Required, one of `school_admin`, `fleet_manager`, `conductor`, `parent` |
| `is_active` | boolean | Required, defaults to true |
| `created_at` | timestamptz | Required, defaults to current time |
| `updated_at` | timestamptz | Required, defaults to current time, maintained on updates by trigger |

The table also requires unique `(school_id, user_id, role)`. Its row-level policy uses `app.school_id`. Policy behavior depends on the connecting role and must be checked with integration tests.
