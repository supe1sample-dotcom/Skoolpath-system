# Step 16 · Parent App

Build verified. Six JVM tests passed with no skips. Debug lint completed successfully. See parent.log. Backend contracts were exercised by the isolated lifecycle, GPS, ETA and Oakridge suites. Mobile runtime deferred. The Step 12–15 prerequisite rerun passed 31 backend tests, dashboard type checking and production build, both Android APK builds and all 8 Conductor and 27 Fleet JVM tests after authorized fixture repairs. No prior app production source changed. Prior test changes are ConductorFixture.kt, ConductorUiTest.kt and Fleet Manager ExampleRobolectricTest.kt. Earlier statements about excluded tests in Steps 14 and 15 describe their original runs.

## Implementation

Under app files/parent app the app module uses build.gradle.kts, main and debug manifests, values/strings.xml and com/example sources. MainActivity, LoginScreen, AddStudentScreen, AttendanceScreen, BusDetailsScreen, StopSelectionScreen, NotificationSettingsScreen, SafeRideComponents, SafeRideModels, SafeRideRepository and SafeRideViewModel now use server records. ParentApi, SessionStore and ParentSnapshot supply transport, encrypted session storage and projection. ParentIntegrationTest covers the projection and synthetic HTTP. Installed theme preferences stay in the same DataStore. No old records are imported or erased.

Use -PBACKEND_URL with an origin only. Wi-Fi was 192.168.29.55. HTTP is for isolated debug builds. Use HTTPS for release. A session must pass server validation before displaying children. The app only selects verified links. Administrator action is required for new links. GPS is schematic and ETA comes from the server. A missing conductor phone, ETA or location stays unavailable. Dismissed alerts are hidden for this session. Read state is persisted through the server.

## Verification and recovery

The APK target is app files/parent app/app/build/outputs/apk/debug/app-debug.apk. Run recovery/step16/parent.ps1 'parent app' from the project root. See recovery/step16 for local logs, checksums and source copies. The main database has no Step 16 migrations. Restore changed Parent sources and Gradle configuration from recovery/step16/parent app and remove only newly introduced files listed above to roll back. Prior test originals are in the three *-original.kt files. Do not replace application data or signing material.

OTP request and verification depend on Step 17. Phone UI, Keystore behavior, physical connectivity and notification presentation are deferred.


Step 17 closed the OTP implementation dependency with isolated automated delivery. See [Step 17](step-17-completion-report.md) for the remaining provider and runtime limitations.
