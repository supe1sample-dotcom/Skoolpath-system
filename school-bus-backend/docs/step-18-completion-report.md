# Step 18 · AUTOMATED INTEGRATION VERIFIED, PHYSICAL MOBILE TESTING DEFERRED

## Evidence

All log paths below are relative to D:/bus/recovery/step18. Tests used local synthetic PostgreSQL data, authenticated clients and isolated API processes. The two main database manifests are identical, including record digests, constraints and 27 verified checksums. No migration, production credentials, public endpoint, or route configuration changes were needed.

- regression.log records 35 backend passes, no failures or skips. The initial scenario.log includes a comparison that omitted two root health routes. The corrected contract.log and final regression include both. The Express router and app together match 88 documented method/path pairs. Payload coverage is behavioral for the tested operations.
- dashboard.log records TypeScript and Vite production builds. Vite warns about a future native configuration loader and build timings. browser.mjs and browser.log cover Edge sign-in, fleet rejection, session restoration, creation, duration and destination controls, import/export, feature overrides, SSE GPS, ETA, attendance, reconnect, end, archive and school isolation. The final HTTP 401 followed logout as expected.
- android-summary.json contains APK digests and counts. Conductor 8, Fleet Manager 27 and Parent 8 JVM tests passed on explicit reruns with zero skips. Android lint had zero errors and 61, 47 and 78 warnings respectively. Each app log and corresponding -jvm.log and -signature.log document the debug build, tests and v2 verification. APKs are in app files/{conductor,fleet manager,parent app}/app/build/outputs/apk/debug/app-debug.apk. Web build output is app files/school-web/dist.

## Application and backend checks

Management and lifecycle tests provision users, a bus, verified siblings, ordered stops, average inbound seconds including the first stop, an explicit destination, a template and assignments. The conductor lists authorized templates and starts the trip. Real HTTP requests and four authenticated SSE roles cover roster initialization, GPS, separate 60 and 180 second child ETAs, fleet school ETA, attendance, correction and persisted alerts. School and fleet history agree after completion. Tests exercise feature overrides, stale contact, withdrawn access, disconnected streams, replay and process restart. The network proxy drops a request before forwarding and a response after commit. The database remains pending at version 0 then pending at version 2. Retrying returns two duplicate acknowledgments with no extra alerts. Existing offline tests cover mixed outcomes, stale samples, conflicts and queue reconciliation.

Clients use configurable origins, bearer headers and server timestamps. The dashboard uses its Vite proxy. GPS clients distinguish connection and fix freshness, and ETA seconds are rounded to minutes for the Parent display. Synthetic clients exercised REST and SSE. The operating system, phone Wi-Fi and mobile UI remain unverified. See [deferred checklist](deferred-mobile-testing-checklist.md). Six-digit OTP uses only the isolated delivery callback. No production SMS or guaranteed remote push.

## Lightweight timing sample

The final run measured 20 GPS posts at 90.6 ms median and 127.4 ms p95. Process RSS increased from 84,013,056 bytes to a sampled peak of 84,484,096. Four initial SSE snapshots took 278 ms. ETA read took 9.5 ms and refresh scan 27.2 ms. A competing attendance pair including notification persistence took 94.2 ms. A two-event batch through the dropped-response proxy took 208.3 ms. These are local observations, not service guarantees.

## Changes and rollback

Updated school-bus-backend/tests/management.test.js and tests/lifecycle.js. Added tests/cross-application.js and tests/openapi-runtime.test.js. Updated project indexes, this report and the checklist. No application production changes were required during Step 18. To roll back the test additions, restore the two edited tests and prior documentation from recovery/step18 and remove the two newly added tests. Leave database history intact. The recovery directory also contains before-step source copies, verification scripts and evidence.

The local Oakridge server was restarted with the verified code. Health returned connected. Use the trusted private Wi-Fi launcher only for synthetic testing. Real destination and duration gaps remain unchanged. Stop here. Step 19 has not started.
