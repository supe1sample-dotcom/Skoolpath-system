# Step 14 — implementation in progress, certification deferred

Starting point is the Step 13 backend with 86 operations, 29 application tables, 27 verified migrations and 31 passing backend tests. 7,507 main records. Android application ID com.aistudio.skoolpath.conductor.kxmpzq and existing signing configuration retained. No backend edits or migrations during Step 14.

## Implementation

See [Conductor mapping](contracts/mappings/conductor.md). Login requires a school code and email. The Android Keystore protects the bearer session. REST polling replaces the live projection after loss of connectivity. GPS and a 30 second heartbeat run under a location foreground service. The app commits events to the account-specific private journal before upload, suppresses local display fields on the wire, and retains rejected chains. Room remains at schema version 1. Reconciliation explicitly archives unsynchronized conflicts locally. Pending events block completion. The new manual retry path bypasses only the temporary delay and continues blocking rejected dependencies. The manual retry regression passed in the final non-screen run.

## Evidence and gaps

D:\bus\recovery\step14 contains before.json and after.json with 16,353 unchanged protected entries. The SQL read-only main-before.json and main-after.json digests matched, including all 27 migration checksums. Step 14 changed the Conductor Gradle app configuration, manifest, MainActivity, BackendApi, local preferences and DAOs, network and GPS monitors, repository, ViewModel, login, home, attendance, sync, trip detail and history screens, repository tests, project indexes, mappings, map and status. New source files are SessionStore.kt, SyncQueue.kt, device/TripTrackingService.kt, ConductorFixture.kt and SyncQueueTest.kt under their corresponding data or test packages.

The JDK 21 and Android SDK 36.1 tools are in recovery/step14/tools. Build-Tools 36.0.0 and wrapper Gradle 9.3.1. The missing google-services.json warning is expected for local REST. The initial debug APK installed successfully on an authorized Redmi Note 4 (API 24). Mobile Wi-Fi /health succeeded against the isolated API. The log contains three 401 login responses. Successful phone login, GPS, heartbeat, screen lock, offline recovery and the remainder of the phone workflow remain unverified. No emulator or laptop Android screen tests. The phone has the initial APK, which predates later changes. Do not rely on that install for final certification.

The first non-screen unit run in unit-first.log recorded 6 passes and 1 failure. ConductorRepositoryTest.kt line 141 expected immediate explicit synchronization after an offline mark, undo and correction. Automatic backoff could delay the manual action. The source correction preserves the original assertion. App testing was deferred by request. The screen suite still assumes obsolete demo fixtures. Use isolated synthetic credentials and the physical phone when resuming. No force-stop or reboot claim.

## Final non-screen validation

The rebuilt debug APK passed apksigner v2 verification. The filtered unit.ps1 rerun in recovery/step14/unit.log passed all seven selected tests with no failures or skips. The results include three repository tests, two queue tests, the application name and the basic unit test. This run excluded Compose screens. ADB listed no attached device when final verification resumed. Both the revised APK installation and end-to-end verification remain pending.

## Recovery and build

From D:\bus\app files\conductor run the recovery/step14/apk.ps1 script using its absolute path. The artifact target is app/build/outputs/apk/debug/app-debug.apk. The development backend origin is configured once via BACKEND_URL, default http://192.168.29.55:3000. Local HTTP is debug only.

For rollback, first preserve later work and the current APK. Stop the app without uninstalling it or clearing data. From D:\bus, restore the Step 14 source copy and move the new files to a separate archive using PowerShell.

```powershell
$archive = New-Item -ItemType Directory -Path ".\recovery\step14\rollback-$(Get-Date -Format yyyyMMdd-HHmmss)"
$base = '.\app files\conductor\app\src'
foreach ($file in 'main\java\com\example\data\SessionStore.kt','main\java\com\example\data\SyncQueue.kt','main\java\com\example\data\device\TripTrackingService.kt','test\java\com\example\ConductorFixture.kt','test\java\com\example\SyncQueueTest.kt') {
  Move-Item -LiteralPath (Join-Path $base $file) -Destination $archive.FullName
}
Move-Item -LiteralPath '.\school-bus-backend\docs\step-14-completion-report.md' -Destination $archive.FullName
Copy-Item -Path .\recovery\step14\copy\* -Destination . -Recurse -Force
```

Do not downgrade a device with pending events. Preserve the private queue and signing key. No database restore is needed.
