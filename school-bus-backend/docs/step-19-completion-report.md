# Step 19 · Automated recovery gate passed

Recovery and evidence are under D:/bus/recovery/step19. Source files were SHA-256 compared before work (verified19.txt in the parent). Matching read-only main manifests cover 29 tables, constraints and 27 migration checksums. Synthetic writes used the loopback test DB.

## Verification

- final.log records 36 backend passes including OpenAPI coverage. Tests interrupt the server with SSE open after GPS insertion, during ETA writes and after the first attendance commit before acknowledgment. Uncommitted history rolls back. Retry returns duplicate then applied, with one alert per event. Separate proxy tests drop requests and committed responses. Restarted processes recover trips, ETA and replay state. Older and previous-trip fixes, missing fixes, stale contact, heartbeat recovery, conflicts, withdrawal and closed-trip rejection are covered.
- A fresh process rejects replay of a consumed OTP and accepts the issued session. Existing tests cover expiry, invalidation and attempt limits. Delivery is synthetic. No SMS or background push claim.
- A slow loopback endpoint, timeout, three refusals, pool connection failure, injected idle error, SQL timeout and rollback exercise recovery. Pool counters return to idle. The web build, TypeScript and Edge logs show a failed bus save retains input, retry succeeds and interrupted SSE reconnects with snapshot refresh.
- summary.txt shows 8 Conductor, 27 Fleet and 8 Parent JVM tests with no failures or skips, three debug builds and zero lint errors. The separate RecoveryQueueTest XML covers simulated expiry, repository recreation and account/school isolation with real Robolectric preferences and a fake session vault. SyncQueueTest covers partial acknowledgments, blocked dependencies and rejection retention. Automatic retry delay caps at 64 seconds. Completion checks for remaining trip events. Fleet and Parent use JVM projections and mock transport or fixtures, including stale tracking, scoped children and corrections. Physical persistence, live radio, notification delivery and OS behavior remain deferred.
- Earlier runs exposed a time-relative older-fix fixture and a missing isolated OTP sink in a child. Both were corrected. External queue source discovery was fixed in queue.gradle.

## Changes and rollback

An idle pool error could terminate Node and an open SSE response could hold shutdown indefinitely. Added a sanitized pool listener in src/config/database.js and stream draining in src/server.js and src/modules/realtime/realtime.routes.js. No API or schema changes. Restore those files, tests/offline.js, cross-application.js, parent-otp.js, the checklist, project-docs feature and test indexes and DEVELOPMENT-STATUS.md from the recovery copy. Remove only the new tests failure-recovery.test.js, interrupt-server.js and recovery-server.js and this report to revert. Restart the API when deploying the restored version. No database restore needed.
