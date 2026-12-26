# Step 9 — Completed

12 December 2026. All 26 criteria passed. The [client contract](contracts/offline-sync-contract.md) and completed-trip restrictions remain unchanged. Late attendance amendments remain blocked. Step 10 was not started.

## Certification

The isolated school_bus_tracking_test runner passed 25/25 in one run with zero failures, skips or cancellations. The foundation security fixture now selects buses without ongoing trips before testing duplicate starts, concurrent starts and reuse. The first certification attempt passed uniqueness but exposed an unrelated first-page assumption in the attendance export test (first.txt). The export orders oldest first, so accumulated fixtures can push a new trip beyond 200 rows. The test now uses the existing from filter with the new trip start and still requires its exact ID. Both original assertion requirements and runtime code are unchanged. All 291 approved application hashes and 29 normalized main table digests matched. No migrations or main writes.

Certification evidence and recovery copies are in D:/bus/recovery/step-09-cert-20261212-181344 including full.txt, check.log, hash inventories and main-before.json and main-after.json. To reverse certification only, compare and restore the saved test files and report without overwriting later changes. The original execution record follows.

## Scope and evidence

Evidence directory D:/bus/recovery/step-09-verified-20261212. The starting backend matched final-07-08-20261212-1642. Only the two later completion report updates differed from the prerequisite manifest. The four application trees matched the approved 291-file inventory. No unexpected concurrent changes were detected. See backendbefore.json, appsbefore.json, copy, save.log, backendsuite.json, backendfinal.json, appsfinal.json and final.log.

The existing POST /api/v1/sync route in src/api.js uses the same attendance, undo and GPS handlers as direct writes. Role and school scope come from authentication. Each valid item rechecks session and membership in its own transaction. UUID locks coordinate direct and offline submissions, while existing database rows and uniqueness constraints provide durable retry evidence. Identity is compared at stored precision. One failed attendance item conservatively blocks later items for the same student and trip in that request. Clients must serialize dependent batches. See the contract for examples, clock tolerance, completion policy and retry rules.

## Acceptance evidence

| Criteria | Result | Evidence |
|---|---|---|
| AC-01 | Pass | Verified source, tests and docs copies against SHA-256 inventory before edits. |
| AC-02 to AC-04 | Pass | tests/offline.js checks invalid envelopes, 100 and 101 items, malformed telemetry, timestamps, oversized items, ordered outcomes and an injected COMMIT failure without a success acknowledgment. |
| AC-05 to AC-08 | Pass | Concurrent identical mixed submissions, changed telemetry, reused identifiers across event types, changed action, repeated batches and an uncheckpointed upload replayed from a second server process. |
| AC-09 to AC-13 | Pass | Undo before mark, blocked dependency, stale version and state, conflicting writers, mark, undo by client UUID, correction, separate capture and receipt times and persisted history. |
| AC-14 to AC-16 | Pass | Backdated synthetic start, day-old samples, stale coordinates and heartbeat, history counts, post-end rejection, completed duplicates and late attendance conflict. Historical attendance amendment authority remains undefined. No edits permitted pending approval. |
| AC-17 to AC-20 | Pass | Expired and revoked tokens, mixed assigned and unauthorized trips, other school, replay after reassignment, rollback and independent Node server processes against the same test database. |
| AC-21 | Pass | Durable queue and reconciliation workflow in offline-sync-contract.md. Application implementation remains outside scope. |
| AC-22 | Pass | Single complete certification run, 25 passed, 0 failed, 0 skipped. See certification full.txt. |
| AC-23 and AC-24 | Pass | Read-only main-after.json matches prerequisite normalized counts and digests for all 29 tables. Both catalogs match all 25 migrations. All 291 application hashes unchanged. |
| AC-25 and AC-26 | Pass | Swagger Parser, AJV and runtime parity verified 83 operations and 177 examples in openapi.json. Contract, report and recovery guidance saved. |

## Test history

Baseline 24 passed. The initial focused invocation was refused by the database guard until DB_NAME was explicitly set to school_bus_tracking_test. An early fixture tried to change an immutable start timestamp and failed. The corrected fixture backdates only its synthetic insert. Focused regression passed 4/4 in focused.txt. The complete isolated runner ran once after implementation, recorded in full.txt. The uniqueness test selected the second bus with an ongoing trip left by that earlier failed setup. The trip ID matched focus2.txt. The targeted close-fixture.mjs checked school, starter, bus, template, snapshot and absence of attendance events and GPS before completing that single test session. No history was deleted. See close-fixture.log and retest.txt. No test assertions were weakened. All 25 distinct cases have passed across runs. The subsequent certification run passed all 25 together.

## Rollback

Stop backend writes and preserve newer work. Compare backendfinal.json with the current files. Restore only this change from copy for src/api.js, tests/management.test.js and the six existing contract files in final.log. Archive the new tests/offline.js, docs/contracts/offline-sync-contract.md and this report separately. Preserve unrelated edits. Revalidate OpenAPI and run isolated tests before restarting. No database rollback is needed. Keep all event history. Suspend offline replay during rollback since older code lacks the new acknowledgment and stale GPS protections.
