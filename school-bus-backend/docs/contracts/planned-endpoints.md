# Planned operation register — NOT IMPLEMENTED

These 15 capability groups track implemented foundations and remaining work; some have implemented foundations. Paths/methods are deliberately TBD: they are not operational API promises and are excluded from OpenAPI. Existing partial operations are explicitly cited. Plan authorization and shape in Step 5/later implementation before adding routes.

| ID | Missing capability | Intended ownership / scope | Existing foundation and unresolved design |
|---|---|---|---|
| P01 | Production OTP delivery/verification and self-service verified child linking | Parent, school and verified guardian proof | Demo challenge/verify implemented, feature-gated and SMS-free. Existing verified link required. |
| P02 | Stop selection operational effects | Own verified child and assigned route | Snapshot read and PUT stop implemented. Selection affects ETA immediately when in the active snapshot. Roster unchanged. |
| P03 | Preference enforcement and notification delivery | Own verified child | Snapshot read and PATCH preferences implemented. Delivery and defaults parity remain open. |
| P04 | Feature Management policy/override read/write and enforcement | School admin writes; scoped effective permissions for each app/entity | No backend model/API/enforcement. Design policy precedence, audit, versioning and role enforcement; UI restrictions are insufficient. |
| P05 | User/profile/membership administration and existing-user linking | School admin with global identity privacy; self profile read | POST /users creates new user/membership. Snapshot includes scoped directory data. No membership management, existing-user link or profile updates. |
| P06 | Password recovery/change and session lifecycle improvements | Verified account owner | No reset/change/refresh/revoke-all endpoints. Existing login/logout retained. Session/user/school activation and SSE expiry need review. |
| P07 | Complete resource management and bounded pagination/filtering | School admin mutations; fleet-manager authority must be decided | Nine collections support list/create/patch only. No delete, detail GET, search, paging or bulk management. Soft-delete via is_active only where column exists; route-stops lack it. |
| P08 | Trip scheduling and management | Authorized school staff with assignment checks | Templates persist local departure time and weekday array. Start/end exist. No date/calendar enforcement, cancellation, rescheduling workflow or offline start. |
| P09 | Parent transport filtering and historical reporting | Verified children only | Snapshot adds role-scoped transport detail, attendance, conductor contact and ETA rows. Dedicated history/pagination and ETA freshness remain open. |
| P10 | GPS history, progress and freshness read/update | Authorized staff; narrowly projected parent state | Raw history GET remains open. Progress and ETA freshness implemented in Step 11. |
| P11 | Attendance correction/history expansion | Authorized staff; parent history read-only | Undo+remark while ongoing exists. No direct marked→absent override, completed-trip correction, bulk/date summaries. Keep client requirements; audit/security decision required. |
| P12 | Device registration and push delivery | Own user devices; school-authorized recipients | device_tokens/notification_deliveries tables exist, no registration API or push worker/provider. Existing REST notifications are not delivered push. |
| P13 | Notification/alert lifecycle and missing producers | Recipient scoped; staff alert permissions | Only picked/dropped/absent producer and read-one API exist. No bus-start/near-stop/inactive producers, read-all, deletion, dismissal undo, acknowledgment or priority schema. |
| P14 | Validated import/export and reporting | Authorized school administrator | Dashboard local Excel import/export only; no server dry-run/import/export jobs, full-history queries or audit. Capped list endpoints cannot produce complete export. |
| P15 | School profile updates and operational fleet metadata | School admin scope | Snapshot reads the school profile. Profile updates, maintenance/device metadata, fleet zones and global operational settings are absent. |

See [gap register](integration-gap-register.md) for priority and source evidence.

## Step 7 status

| ID | Current status |
|---|---|
| P04 | Supported school switches and endpoint enforcement are implemented. Individual overrides, category appPermissions and read-projection visibility remain planned. |
| P05 | Conductor directory/detail/profile/membership operations and parent directory are implemented. Shared global identity edits and existing-user linking remain restricted. |
| P06 | Administrator conductor credential reset and session revocation are implemented. Self-service recovery, change and refresh remain planned. |
| P07 | Master-data detail reads, filtering, bounded pagination, validated writes and archival are implemented. Fleet Manager mutation permissions remain restricted. |
| P08 | Template editing, conductor assignment and equal-departure conflicts are implemented. Calendar lifecycle and duration-based scheduling remain planned. |
| P14 | Student JSON preview/transactional import and paged exports are implemented. Frontend adapters, spreadsheet formatting and snapshot exports remain future work. |
| P15 | School profile settings are implemented. Maintenance, device and fleet-zone metadata remain planned. |

## Step 7.1 update to P04 / G10

School features, category application gates and individual overrides now use the existing schools.management_features JSONB column. The reserved overrides object is keyed by entity type, UUID and permission. Administrative PUT replaces one scoped override set and appends an audit record. GET /me/features resolves the caller's flags. This supersedes earlier statements describing overrides as planned. App-only controls and unresolved presentation behavior are listed in mappings/school-dashboard.md.
