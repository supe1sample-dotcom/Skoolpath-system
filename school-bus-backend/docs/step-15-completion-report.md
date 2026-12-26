# Step 15 Fleet Manager — physical verification pending

## Baseline and scope

The user authorized Step 15 with Step 14 certification still pending. Baseline of 86 backend operations, 29 application tables, 27 migrations, 7,507 main records and 31 passing backend tests. No server code, schema, authorization or API changes. Gradle retains com.aistudio.fleetmanager.bxtkqm, SDK 24 minimum and SDK 36 target. Local debug origin is http://192.168.29.55:3000, configurable with -PBACKEND_URL. Use HTTPS outside the isolated development network.

## Implementation

See [Fleet Manager mapping](contracts/mappings/fleet-manager.md). The existing Compose navigation, filters, themes and notification preferences remain. The app uses encrypted session restoration, authorized snapshots, paginated history, live GPS and ETA, notification read and server trip lifecycle requests. The REST fallback runs every 30 seconds. Server events trigger refreshes. No server replay assumption. Cached operational data is kept in memory only. Failed refresh marks it offline and suppresses live markers. Reopening requires fresh authorization. The legacy Room database is preserved. The server supplies the effective permissions and redacts resources. Local mutations of buses, crew and templates are refused. Some forms remain visible for compatibility. Password reset requires administration. The schematic uses relative GPS positions. It does not supply street navigation or estimate arrival times.

## Evidence and acceptance

D:\bus\recovery\step15 holds before.json, the verified copy, after.json and the pre/post manifests. Parent App 108, School Dashboard 16,111 and Conductor 1,850 file/directory entries matched exactly before subsequent final testing. Read-only main database digests match, SHA-256 67A615FC63CCB85EBE47EF85C5D5231550EDCAA2AF54B4BDFD7891A6902E77C5. All 27 migration checksums verified. No changes to PostgreSQL network exposure.

The initial compile failed in map and snapshot code. After correction the final debug build and all four selected tests passed with zero failures or skips. FleetSnapshotTest verified missing fixes, stale versus fresh tracking, ETA availability and historical school-local records. ExampleUnitTest covers arithmetic only. The APK passed apksigner v2 verification. See build.log and subsequent unit.log. No live Android backend session has been verified. The legacy screen suite retains its original assertions using a test-only demo harness. Those assertions do not verify the new repository. Only the filtered, non-screen tests are authorized on the laptop. Missing local Google Services configuration is expected for the REST build.

The Redmi was absent from ADB at the final testing stage. Device login, role isolation, data display, mutations, alerts, GPS, ETA, attendance changes, reconnect, restart, expiry, cached-state presentation and visual preservation remain unverified. No Android screen was launched on the laptop. Certification is withheld until these checks and required tests pass. Local setup requires school destination IDs and complete route timing for reliable school ETA.

## Changes and recovery

The exact modified file inventory is recorded in changes.txt alongside the manifests. From D:\bus\app files\fleet manager run & ..\..\recovery\step15\unit.ps1 in PowerShell with the Step 14 JDK and SDK present. Debug artifact target is app\build\outputs\apk\debug\app-debug.apk.

To roll back, archive any later work first. From D:\bus run the following in PowerShell. This restores tracked source and documentation from the recovery copy. Preserve signing keys and device data. No SQL rollback is required.

```powershell
$archive=New-Item -ItemType Directory -Path ".\recovery\step15\rollback-$(Get-Date -Format yyyyMMdd-HHmmss)"
$root='.\app files\fleet manager\app\src'
foreach ($file in 'main\java\com\example\data\SessionStore.kt','main\java\com\example\data\repository\FleetSnapshot.kt','test\java\com\example\LegacyFleetFixture.kt','test\java\com\example\LegacyRoomRepository.kt','test\java\com\example\FleetSnapshotTest.kt') {
  Move-Item -LiteralPath (Join-Path $root $file) -Destination $archive.FullName
}
Move-Item -LiteralPath '.\school-bus-backend\docs\step-15-completion-report.md' -Destination $archive.FullName
Copy-Item -Path .\recovery\step15\copy\* -Destination . -Recurse -Force
```
