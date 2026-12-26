# GPS and connectivity

## Writes

POST `/api/v1/trips/{id}/locations` with a current staff bearer session. Replace the example time with the actual in-trip capture instant.

```json
{"client_location_id":"39b407af-d1e2-45a3-97e2-42847c23a701","latitude":12.91,"longitude":77.51,"speed_kmh":0,"heading":21,"accuracy_meters":4,"device_recorded_at":"2026-12-12T05:15:30.120Z"}
```

Optional trip_id must equal the path UUID. Use finite JSON numbers, latitude ±90, longitude ±180 inclusive. Optional nullable telemetry ranges from zero to 999999.99 km/h, 359.99 degrees and 99999999.99 meters respectively. Send ISO date and time with seconds and Z or offset, at most 40 characters. Precision is milliseconds, six coordinate decimals and two telemetry decimals. Stationary fixes are valid.

School admins and fleet managers retain school trip access. Conductors must have started the trip, still hold the assignment and have conductor.gpsAccess and liveGps.busAppGpsCollection. The authenticated school transaction locks the trip and event UUID. Same persisted payload returns duplicate. Conflicts including attendance collisions return 409. History and live changes commit together. Compare server_received_at with device_recorded_at for delay. No history pruning or public raw history listing.

Only a strictly newer ongoing fix younger than the configured stale threshold and no later than receipt advances position. Only direct such fixes advance contact to the server transaction timestamp. Trip start initializes contact. Completed trips accept in-trip history only. A future capture within the existing 60-second clock tolerance is history only. Later captures are invalid. Use [sync](offline-sync-contract.md) for queued data, adding type location and trip_id. A fresh newer sync fix may advance position, never contact. The live response flag indicates position advancement.

When GPS is unavailable, the authorized conductor can POST an empty object to `/api/v1/trips/{id}/heartbeat` while connected. The response contains last_heartbeat_at. Never queue heartbeat requests. This endpoint measures authenticated session contact, with no device identity attestation. Requests with valid credentials are live signals. Clients must send delayed data through sync.

Limits per process and user in a fixed minute window are 120 direct GPS and heartbeat attempts combined and 600 sync GPS items. Excess direct attempts return 429. Excess sync items return retryable without blocking attendance. Windows reset on restart. The JSON body cap is 1 MiB and each serialized sample is capped at 4096 bytes.

## Read model

Fleet and school views use GET /api/v1/fleet/live. Assigned conductors receive live data only for their own ongoing trips. Verified parents use /api/v1/me/children/{id}/status for the latest attendance-backed trip. Only ongoing matching trips expose tracking there. Snapshot and /events retain their existing scope and feature controls. Disabled GPS fields are withheld or null. An active fix must match history for the same trip, bus, capture and coordinates. A subsequent trip hides prior telemetry until its own fix. End clears the active reference. Management can still see the last known position.

- tracking_active indicates an authorized ongoing tracking session. Ignore the compatibility offline label when inactive. It says nothing about physical device power or network state.
- connection_status is online for active sessions with recent server last_heartbeat_at, otherwise offline.
- location_freshness is unavailable without a permitted fix, fresh within the capture window and stale otherwise. last_location_at is capture time.
- tracking_available requires active tracking and a fresh fix. Always check connectivity separately.

GPS_CONTACT_SECONDS and GPS_STALE_SECONDS accept integer seconds from 1 to 86400. Each defaults to the existing 90 seconds as a configurable technical setting. At the boundary the signal expires. REST computes on read and SSE on each existing five-second poll. No expiry writes or additional timers.

## ETA reader

Inside schoolTransaction call `await etaInput(client, tripId)` from src/modules/gps/tracking.js. A single query returns null outside a matching ongoing session. Otherwise it returns trip_id, bus_id, route_id, telemetry, timestamps, tracking fields and stops ordered by trip_stop_progress.stop_sequence. Each stop includes route_stop_id, stop_id, sequence, coordinates and current route_stops.average_travel_seconds_from_previous_stop. Check for missing stops and durations. Use only fresh available fixes and evaluate connectivity before publishing. The trip lock covers progress and estimate writes. [Server ETA](eta-contract.md) consumes the input on live signals and background refresh.
