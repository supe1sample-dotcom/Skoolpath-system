# Deferred mobile testing

Every item is unverified. No physical device, emulator or instrumentation run was performed during Steps 16–18. The following is a future checklist only.

## Conductor

- [ ] Install and open the signed debug APK. Verify navigation, rotation, text layout and accessibility.
- [ ] Verify phone Wi-Fi to the laptop, disconnection and reconnection, permission dialogs and denials.
- [ ] Exercise Android Keystore, account changes, session expiry and logout.
- [ ] Verify screen lock, process death, force-stop, reboot, power consumption and OS background limits.
- [ ] Inspect actual notification presentation and permission behavior for supported alerts.
- [ ] Verify GPS accuracy and timestamps on a real route, heartbeat, foreground service notification, background and screen-lock tracking.
- [ ] Verify Room and private queue persistence, delayed sync, conflicts and attendance undo across termination and reboot.

## Fleet Manager

- [ ] Install and open the signed debug APK. Verify navigation, rotation, text layout and accessibility.
- [ ] Verify phone Wi-Fi to the laptop, disconnection and reconnection, permission dialogs and denials.
- [ ] Exercise Android Keystore, account changes, session expiry and logout.
- [ ] Verify screen lock, process death, force-stop, reboot, power consumption and OS background limits.
- [ ] Inspect actual notification presentation and permission behavior for supported alerts.
- [ ] Check real bus freshness, connectivity timeout, map accuracy, school ETA and historical details.
- [ ] Verify legacy Room preservation, refresh after login, permissions changes and recovery from lost SSE.

## Parent

- [ ] Install and open the signed debug APK. Verify navigation, rotation, text layout and accessibility.
- [ ] Verify phone Wi-Fi to the laptop, disconnection and reconnection, permission dialogs and denials.
- [ ] Exercise Android Keystore, account changes, session expiry and logout.
- [ ] Verify screen lock, process death, force-stop, reboot, power consumption and OS background limits.
- [ ] Inspect actual notification presentation and permission behavior for supported alerts.
- [ ] Check child switching, stop selection and current attendance on a moving bus. Verify precise location and freshness labels.
- [ ] Check DataStore retention and no exposure between sessions. Verify the Android channel, tap target, unread count and duplicate suppression.
- [ ] Verify production OTP receipt once an approved delivery service is configured. No production SMS today.
- [ ] Evaluate any requirement for immediate push while disconnected or terminated. Current local SSE and refresh cannot guarantee it.

## Step 19 follow-up
- [ ] Force-stop and reopen with queued marks and undo, expire the login and switch schools. Confirm durable pending IDs return only for the original actor and completion stays blocked.
- [ ] Restore Wi-Fi after an interrupted GPS upload. Check heartbeat, ETA, active trip, independent child views and unread counts against the dashboard after reconnection.
