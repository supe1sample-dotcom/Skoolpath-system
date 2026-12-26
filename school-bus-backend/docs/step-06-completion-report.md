# Step 6 completion report

Verified 12 December 2026 against the isolated PostgreSQL test database using synthetic fixtures.

## Security changes

- Password login keeps salted scrypt and runs the password check for unknown accounts using a fixed dummy digest. It validates the request fields before lookup and limits attempts to ten per source IP per minute per backend process. Authentication failures use generic messages.
- Sessions retain random 32-byte bearer tokens, SHA-256 digest storage and seven-day expiry. The API validates session status and active account, school and membership. Logout revokes the current session.
- Current bus assignment and trip starter ownership govern conductor history, roster, attendance, GPS, ETA, snapshots and SSE. An inaccessible trip behaves like an unknown trip. Fleet managers retain school operational reads and trip operations. School administration and the guardian-link catalog require a school administrator.
- Parent child data requires an active student and an active verified link. Stop writes check the child's template assignment and the selected stop's route. Parent snapshots restrict trips, attendance, ETA and tracking to the linked children. The inbox stays recipient-scoped.
- Trip path IDs control direct submissions. Mismatching body IDs fail validation. The server authorizes each offline event independently and checks duplicate event ownership and request fields before returning stored attendance. Tracking projections check that location data belongs to the relevant active trip.
- SSE checks the bearer, effective membership and object permissions between snapshots. It closes the connection after expiry, revocation or lost permissions and clears pending polling on disconnect.

## Verification

| Criteria | Isolated evidence |
|---|---|
| AC-01 | Recovery originals verified with SHA-256. Test originals were reconstructed byte-for-byte and matched the prior recorded hashes. |
| AC-02–AC-05 | HTTP tests cover valid and invalid login, invalid fields, missing and invalid tokens, opaque token digest storage, expiry, revocation, disabled account, school and membership, and throttling. The network error test checks sanitized REST and sync responses. |
| AC-06–AC-10 | Role and object rules documented. HTTP tests cover administrator, fleet manager, conductor and parent, including fleet mutation denial, unrelated trips, unlinked children and mismatched stop assignments. |
| AC-11–AC-13 | Two populated schools, denied cross-school REST reads and writes, cross-school FK rejection, fail-closed tenant context and pool reuse after commit and rollback. The isolated catalog confirms 27 RLS-protected relations, 37 composite school FKs, and a runtime role without ownership, superuser privileges, RLS bypass or membership in an elevated role. |
| AC-14–AC-16 | A mixed batch accepts only the authorized GPS item. Nonempty conductor and parent streams filter unrelated rows. Separate open streams close after logout, token expiry and assignment withdrawal. |
| AC-17 | 21 passed, 0 failed, 0 skipped. The baseline was 20 passed. |
| AC-18 | Step 6 ran database operations only against `school_bus_tracking_test`. Main database access and migrations were unnecessary. |
| AC-19 | 295 files in the four application codebases match the last recorded SHA-256 manifest. |
| AC-20 | Updated contracts, integration gaps, SSE documentation and the permission matrix. OpenAPI validation passed for all 55 operations. |

The recovery directory contains `baseline.sha256`, `tests.log`, `runtime-catalog.json`, `app-hash-comparison.json` and `openapi-validation.log`.

## Remaining limitations

- Production parent OTP and SMS, password reset and temporary-password issuance remain unimplemented. Existing demo authentication requires the dedicated demo flag and designated synthetic school.
- Password login rate limits are process-local. Multiple instances would need shared rate-limit enforcement.
- Conductor handoff, broader fleet management permissions, and SSE replay and throughput are outside this step. SSE authorization changes take effect on the next poll, normally within five seconds plus query time.
- Verification ran through loopback against isolated fixtures. The LAN backend was outside the verification run. Local HTTP is for synthetic development data.

## Rollback

Use the verified originals under `D:\bus\recovery\step-06-20261212-115914`. Restore `src/api.js`, the two changed tests and the edited contract documents if rolling back Step 6. Remove the two Step 6-only documents, `docs/contracts/permissions.md` and this report, if a full documentation rollback is required. The step made no schema or primary database changes, so rollback requires no database restoration. Restart the backend if the code had been loaded into a running process.
