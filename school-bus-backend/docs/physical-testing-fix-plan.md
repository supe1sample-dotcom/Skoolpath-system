# SkoolPath physical testing • Before and after

14 December 2026 · Draft during Batch 6 · [Evidence and reproduction steps](physical-testing-bug-register.md)

“After” describes the intended result. No fixes have been applied or retested. Seven open defect reports include two provisional findings. Three usability requests are tracked separately.

## Example • Parent attendance for Student 1-9

**Before** — Separate pickup and drop cards. The phone displayed 05:16:35 for pickup.

**After** — One card for Demo Student 1-9, with the date on one line and the drop time under the Home icon.

| Date | Pickup | Drop · Home |
|---|---|---|
| 14/12/2026 | 10:46 AM | 11:17 AM |

The example uses the recorded server times in India, with seconds omitted. The phone recorded boarding at 10:44:52 AM while offline. The server accepted it at 10:46:35 AM. Preserve both timestamps. Changing which time represents boarding would require a separate contract decision.

## Recommended fixing order

| Order and ID | Before | After and acceptance check |
|---|---|---|
| 1 · PA-003 · High, provisional | Wrong child name reported. All four demo names share the first word. Home and Attendance hold separate selections. | Show full name and admission number. Select 1-9 on Home and verify Attendance shows DEMO-009 and its history. Switch to 1-7 and verify no previous child data remains. |
| 2 · FM-001 · High | Fleet Map showed a grid without a visible bus. Location was stale. | Show a geographic map and distinguish fresh, stale and unavailable locations. Verify a fresh DEMO-2 fix against its stored coordinates. Test stale markers separately. |
| 3 · TRIP-001 · Medium, provisional | Boarded students reportedly disappeared after completion. The affected screen is unconfirmed. | Identify the screen first. Completed history should retain the three boarded and two absent students after refresh and reopening. Active tracking should end. |
| 4 · PA-005 · Medium | Pickup and drop create separate Parent cards. | Group by child and local school date. Keep both trip IDs. Undo a drop and verify only the drop time clears. |
| 5 · DASH-001 · Medium | Drop creates another Dashboard row. | Show five daily rows for DEMO-2 with P (Present), A (Absent) and D (Deboarded). Keep completed records read-only. Verify both trip histories still contain five records each. |
| 6 · PA-001 · Medium | Parent shows UTC time. Absence time is missing from the card. | Format time in Asia/Kolkata using a 12-hour clock. Check 10:46 AM pickup for 1-9 and 10:35 AM absence for 1-7. |
| 7 · PA-004 · Low | Date passed through as year-month-day. Exact wrapping remains unverified. | Show 14/12/2026 on one line. Check narrow screens and enlarged text for clipping. |

**Absence rule** — For 1-7 and 1-8, show morning absence and hide deboarding status, D and drop time in attendance views. Keep the full pre-start drop roster visible and read-only (CON-001, expected behavior). Preserve independent afternoon records. Flag any actual drop after a morning absence for review so it remains traceable.

## Requested improvements

| ID | Before | Proposed after |
|---|---|---|
| PA-002 | Selecting an attendance child lacks the requested detail view. | Tap to see full name, admission number, class, section and assigned bus for an authorized child. |
| FM-002 | Active Buses shows only an online count. | Show online/total, such as 1/2, and update automatically when connectivity changes. |
| FM-003 | ETA availability is unclear. Source already includes a refresh control. | Show 5:10 PM or -- with a visible per-bus refresh button. Verify a tap refreshes only the selected bus. |

## Investigate before assigning a fix

- Background GPS paused for 5 minutes 8 seconds while heartbeats continued. The screen-lock test window included a 69-second location gap. Repeat with recorded lock times and compare foreground and background uploads.
- Early location records lacked accuracy. Compare the phone reading, submitted telemetry and stored accuracy on a fresh test trip.
- No ETA appeared during the observed checks. Verify valid location and route progress within Wi-Fi coverage before judging arrival accuracy. Do not simulate movement.
- Batch 6 is pending. No TEST-011 record or student write request was found at the last check. This alone does not establish a defect.

Retest each approved change on the phone and dashboard. Compare screen results with the API and PostgreSQL, record the build and evidence, and keep the original event history intact.


## Selected implementation scope

The proposed table above is the original plan. The current implementation covers DASH-001, the morning absence display rule, TRIP-001, PA-002 and FM-002. See the [implementation follow-up](physical-testing-bug-register.md#implementation-follow-up-for-selected-requests) for verification status. FM-003 is excluded.
