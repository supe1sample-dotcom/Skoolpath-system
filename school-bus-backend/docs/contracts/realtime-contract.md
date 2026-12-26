# SSE contract (implemented)

GET `/api/v1/events` with `Authorization: Bearer <token>`. Standard API middleware authenticates before headers. No token query parameter, cookie login, WebSocket, channel subscription or Last-Event-ID support. Native browser EventSource cannot set this bearer header; future dashboard integration needs a fetch-based SSE client or a separately designed secure auth mechanism. Current backend has no CORS middleware.

Response headers: Content-Type text/event-stream, Cache-Control no-cache, Connection keep-alive. Queries run immediately and approximately five seconds after each completed poll. The initial state is always an array, possibly empty. State replaces the previous projection. Identical projections produce a comment heartbeat unless a refresh is due.

```text
event: state
data: []
id: 1:state

event: refresh
data: ["management","notifications"]
id: 2:refresh

: heartbeat

```

OpenAPI schemas `ParentState` and `StaffState` specify exact fields/types/nullability:

| Role | Snapshot rows |
|---|---|
| parent | student_id, status, version, trip_id, trip_status, latitude, longitude, last_location_at, estimated_arrival_at. Active verified linked children with attendance on ongoing trips only. The latest ongoing attendance-backed trip per child appears, ordered by student UUID. REST prioritizes ongoing trips, falling back to the latest completed trip. Both use started_at and trip UUID as tie-breakers. Students must be active. |
| school_admin, fleet_manager, conductor | trip_id, status, bus_id, attendance_totals when authorized, latitude, longitude, last_location_at, route_stop_id, estimated_arrival_at. Management roles receive school ongoing trips. Conductors receive ongoing trips they started on currently assigned buses. Stops follow trip sequence, capped at 200 state rows. A trip without progress has a null stop.

Decimal coordinates are strings/null. Parent fields use attendance status; staff `status` is session status. Parent ETA uses the selected trip stop with roster fallback. Bus live state matches the active trip and coordinate provenance. Consumers must key parent rows by trip/student and staff rows by trip/route-stop; do not assume one row per bus. These are complete query snapshots within each query's limits, never deltas. Completed trips disappear, so reconcile with REST history to learn completion; do not infer deletion. Trip start and completion, attendance including undo, GPS, freshness, connectivity, progress and ETA are state transitions. Both projections cap at 200 rows. Use REST for overflow and history.

Refresh invalidates REST data. For administrators, management tracks school audit insertions. Notifications tracks the visible recipient window of 100 IDs and read timestamps. Attendance tracks staff-visible trip version sums even if totals return to their prior values. Re-read permitted rosters and history. Every sixth poll sends snapshot to reconcile other management changes, bounded projections and coalesced transitions across roles. No notification content or audit rows travel in refresh.

Each poll revalidates session expiry, revocation, account and school activation, and the effective membership role. Losing access to a previously authorized child or bus ends the stream. The server clears the pending timer on response close. Poll errors end the stream.

Effective policy changes also close the connection. Limit four streams per session and 64 per process (429), 512 KiB per poll, 30 seconds socket idle. Backpressure ends the stream on the next poll. One outstanding poll per connection. Revalidate each actor separately.

## Recovery

Use one authenticated fetch reader per session. Abort on logout, replacement or 20 seconds without bytes. On EOF, failure or restart mark stale and reconnect with jittered exponential delay from 1 to 30 seconds. Stop on 401/403, clear restricted data and reauthenticate or resolve access. After every connection, subscribe first and reconcile authorized REST views including notifications, trips, roster and live fleet or child status. Buffer invalidations during reads and repeat affected reads if dirtied. Discard results of superseded reads and old connections. IDs are poll number and event name separated by a colon. Accept only increasing numbers per name within this connection. Reset counters on reconnect. Never reduce an attendance version for the same trip and student. No durable replay or delivery SLA.

The actor REST snapshot uses a separate cache and polling contract. It shares the [GPS projection](gps-connectivity-contract.md) with REST and SSE. Conductor and parent REST snapshot refreshes do not require SSE replay.

Staff bus_id comes from the session. Totals include total, pending, boarded, deboarded and absent. Refresh the roster for individual versions after changes. Polling may coalesce a mark and undo between snapshots.

## Offline replay

The stream still reports authorized snapshots. A snapshot is never a queue acknowledgment. A duplicate or history-only GPS upload leaves live state unchanged. Intermediate attendance versions may fall between polls. Use event history and the [sync response](offline-sync-contract.md) to reconcile.

Both state shapes include last_heartbeat_at, connection_status, tracking_active, tracking_available and location_freshness. Disabled GPS nulls these fields. Expiry changes the next snapshot even without a write. Stream comment heartbeats never update bus contact.

[Server ETA](eta-contract.md) defines remaining_seconds, calculated_at, eta_quality, progress_status and eta_availability for REST and SSE. Staff rows include school_destination and stop_sequence. Disabled ETA fields are null.
