# Offline synchronization

POST /api/v1/sync uses a bearer session, active school membership and the existing staff roles. Conductors need their own trip and a current assignment even on retries. Policies still apply. The server derives identity and school. Send only events, in order, with 0–100 entries and a 1 MiB total JSON limit. Each flat entry allows 4096 bytes after JSON serialization. Unknown fields are invalid. Trip start and end stay online.

## Example request

~~~json
{"events":[
  {"type":"attendance","trip_id":"24effcf9-c988-4040-b983-88d358385b82","student_id":"dbba3cb9-7c45-44e3-b228-d04b5baa680b","client_event_id":"41e5280d-5983-4437-b7eb-738e3a138d41","action":"mark_boarded","expected_version":0,"device_recorded_at":"2026-12-12T05:15:29Z"},
  {"type":"location","trip_id":"24effcf9-c988-4040-b983-88d358385b82","client_location_id":"39b407af-d1e2-45a3-97e2-42847c23a701","latitude":12.91,"longitude":77.51,"device_recorded_at":"2026-12-12T05:15:30Z"}
]}
~~~

## Example response

~~~json
{"results":[
  {"id":"41e5280d-5983-4437-b7eb-738e3a138d41","ok":false,"outcome":"conflict","code":"CONFLICT","message":"Attendance version conflict","current":{"status":"absent","version":1}},
  {"id":"39b407af-d1e2-45a3-97e2-42847c23a701","ok":true,"outcome":"applied","value":{"stored":true,"live":false}}
]}
~~~

## Event identity and order

Generate one UUID per logical event across both types. Retry immutable payloads. Matching uses the committed row within school scope. Transactions lock the trip and client UUID. The database retains the original attendance action and GPS sample. An ID collision with different canonical content conflicts. Times compare by instant at millisecond precision. Supply ISO timestamps with zone. New captures must fall on or after trip start, at most 60 seconds ahead of server time and no later than trip end. No age cutoff applies to valid in-trip history.

Attendance uses mark_boarded for pickup, mark_deboarded for drop or mark_absent from pending. Supply a nonnegative integer expected_version. Undo uses action undo and the latest eligible undo_of_event_id or undo_of_client_event_id. Both must agree when present. It restores pending and increments version. A correction needs a fresh UUID and the new version. Never order by device time alone. A committed attendance response includes value.event and value.attendance. On replay the current version may exceed the original event version.

GPS requires numbers in latitude [-90,90] and longitude [-180,180]. Optional nonnegative speed_kmh, heading and accuracy_meters allow up to 999999.99, 359.99 and 99999999.99 respectively. Use six decimal places for coordinates and two for telemetry to match database precision. Omitted and null telemetry are equivalent. Only strictly newer, nonfuture samples younger than GPS_STALE_SECONDS (default 90 seconds) on ongoing trips can advance live state. History alone never refreshes connectivity. Server receipt time remains distinct from capture time.

## Completion policy

Authorized duplicates remain confirmable after completion. New in-trip GPS is history only. Reject post-end captures. New late attendance and undo remain visible conflicts even if captured in-trip. No reopening or automatic edits. Approval is still needed on whether a verified in-trip mark or undo may amend a completed trip, who may approve it, and how amended summaries and notifications should be audited. Assignment withdrawal blocks replay.

## Durable Conductor queue

1. At capture, persist payload, stable UUID, account, school, trip, local sequence, dependencies and pending status atomically before presenting local success. Keep optimistic state separate.
2. When the local backend is reachable over Wi-Fi, verify the authenticated account and school. Quarantine other partitions on account or school change. Restore pending and uncertain in-flight work after device, application or server restart.
3. Send ordered batches. Serialize each trip/student chain across requests. Wait for confirmed predecessors before sending dependent batches. Independent GPS and other students may proceed.
4. Process results by position and matching UUID. A malformed ID can return null. HTTP 200 alone confirms nothing. Only ok true with applied or duplicate permits a durable local acknowledgment and dequeue. Save server IDs and versions atomically. Never simulate success or call markAllSynced().
5. On interrupted upload, missing response, retryable outcome or HTTP 5xx, retry unchanged uncertain entries with jittered exponential backoff from 1 second capped at 60 seconds. Keep attempts durable. Refresh expired or revoked sessions through reauthentication on 401 or UNAUTHORIZED. Verify the same identity before resuming.
6. Retain invalid, unauthorized and conflict outcomes for visible review. DEPENDENCY_FAILED blocks later entries for that trip/student in this batch. Resume only after resolving the predecessor. Fetch authorized roster and history before proposing a new explicit correction. Never force a version, regenerate an ordinary retry ID or compact history. Keep any failure with an unknown outcome pending.

Sync never advances contact, even when a position advances. GPS attempts above 600 per user per process per minute are retryable. Heartbeats are live only. See [GPS](gps-connectivity-contract.md).
