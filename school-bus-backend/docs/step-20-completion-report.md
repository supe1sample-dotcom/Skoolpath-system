# Step 20 · Performance and security verification

## Acceptance and evidence

The automated gate passed in the isolated build and test environment. Deployment remains blocked. See [security readiness](security-readiness.md) for identity, permission, isolation, network, transport, dependency and lint findings and [performance baseline](performance-baseline.md) for workload, host measurements and query plans.

D:/bus/recovery/step20 contains the pre-change source copy, SHA-256 verified against the workspace before edits (verified20.txt in the parent folder). Read-only manifests matched across both steps, covering all 29 application tables, constraints and 27 migration checksums. No schema changes. Synthetic fixtures used the guarded loopback test database.

- workload.log and stats.txt record 95 successful HTTP calls at 26.86 ms median, 116.68 ms p95 and 378.80 ms maximum with up to two buses and four SSE streams. Ten ETA refresh scans had 26.06 ms median. No pool waiters sampled. No new indexes.
- regression.log records 37 backend passes with zero failures, cancellations or skips and 88 operations matched against OpenAPI. Tests cover production rejection, application roles, management fields, malformed and oversized inputs, headers, authentication, session invalidation, tenant boundaries and recovery.
- summary.txt and per-app logs record debug builds and JVM reruns for Conductor 8, Fleet 27 and Parent 8, zero failures or skips. Lint had zero errors and 61, 47 and 78 warnings respectively. dashboard.log, types.log, browser.log and workbook.log cover production build, TypeScript, Edge management failure and recovery, SSE, workbook parsing and import/export.

## Defects and decisions

Fixed inappropriate Wi-Fi opt-in to demo authentication and closed access through existing demo sessions. The release Parent code now excludes test identifiers. Removed framework header disclosure and added cache, framing, referrer and content-type protections. Replaced the affected SheetJS dependency. No migration, UI, navigation, signing or Windows changes. No live server deployment. The existing process still requires replacement before relying on the fixes. Real data use also requires trusted transport, network perimeter verification, production OTP delivery and physical device verification. No SMS or background push assurance.

## Change inventory and rollback

- Backend src/app.js, src/modules/authentication/authentication.routes.js and parent-otp.js, src/modules/realtime/realtime.routes.js and start-oakridge-demo.ps1.
- tests/management.test.js and oakridge.test.js, new tests/security-boundaries.test.js and local-workload.js. Updated docs/contracts/openapi.yaml, business-rules.md and parent-authentication-contract.md.
- Parent app/src/main/java/com/example/data/ParentApi.kt and new app/src/{debug,release}/java/com/example/data/DemoAccess.kt. Dashboard package.json and bun.lock.
- PROJECT-MAP.md, DEVELOPMENT-STATUS.md, project-docs API, configuration, feature, file and test indexes, this report and its two linked documents.

For rollback restore the listed pre-existing files from matching relative paths in recovery/step20. Remove only the listed new files and new reports if reverting. Restore dashboard dependencies from the matching frozen lock and rebuild the affected apps. Keep any reverted demo backend isolated because the prior launcher enabled fixed codes. No database restore or session history deletion is required.

## Release credential check

All three compileReleaseKotlin tasks succeeded. release-check.log records zero matches against known Oakridge passwords and tenant marker across 673 compiled Android class files and 36 dashboard files. The Android check also examined fixed-code and phone literals. Release packaging, signing and installed behavior remain unverified. Compiler warnings about redundant conditions, safe calls and deprecated icons are separate from Android lint.
