# Integration gap register

The following items remain open. Step 6 resolved the access gaps G01, G02 and G17 and addressed G15 per-event authorization and retry checks. These are source-observed differences, not new implementations. P IDs refer to [planned operations](planned-endpoints.md). Priority describes integration impact, not a claim that the existing prototype is production-ready.

| ID / priority | Evidence and impact | Required future resolution |
|---|---|---|
| G03 / high | Demo parent auth and staff sessions are implemented; fleet app caller wiring and production parent proof remain incomplete. | P01/P05/P06; production verified proof and session lifecycle. |
| G04 / high | Conductor queues UUID attendance and GPS events and removes successful IDs after /sync; rejected entries remain pending. Dashboard queue is local. | Implement the [durable client workflow](offline-sync-contract.md) and reconciliation UI. Backend outcomes and ordering are available. Trip start/end remain online. |
| G05 / high | Conductor forceOverride permits marked→absent; undo restores arbitrary prevStatus. Backend undo only latest event→pending and no completed edits. | P11: preserve correction/undo UX requirements and define authorized server workflow. Do not map Present blindly for drop. |
| G06 / server resolved | Ordered arrival and duration ETA are implemented. | Validate radius in field conditions. Missed stops need review. |
| G07 / high | Parent snapshot/read and stop/preference writes exist. Selected stop controls ETA only. Local default differs from the DB default. | P02/P03/P09: integrate preferences and server availability states. |
| G08 / high | Fleet management mutations remain local; backend generic writes only school_admin. Snapshot exposes a scoped directory without profile writes. | P05/P07: define fleet permissions and lifecycle operations. |
| G09 / high | Templates persist local departure and weekday codes. Clients still need explicit distinction between template availability and session lifecycle. | P08: calendar/cancellation rules and UUID-based projections. |
| G10 / high | FeaturePolicyCategory/IndividualFeatureOverride live in dashboard localStorage only. | P04 server-owned policy model and enforcement; no current security guarantee. |
| G11 / high | notification tables exist, but only attendance producer; no device endpoint/delivery worker. | P12/P13; distinguish inbox/read state from push delivery and staff alerts. |
| G12 / medium | Numeric/bigint responses are strings, /me camelCase while rows snake_case; health errors differ; missing NOT NULL/trigger constraints map to 500. | Explicit client decoding; Step 5 error consistency, validation, outage classification. Do not rename current fields now. |
| G13 / medium | SSE snapshots have no replay/ID; joined-row LIMIT 200 may truncate stops/trips. Browser EventSource cannot attach bearer; CORS absent. | Preserve SSE, define auth-compatible transport, snapshot replacement/reconciliation and origin policy. |
| G14 / medium | No pagination/filtering, exports use local datasets. Route UI viewport x/y is not lat/lon; distance/maintenance/device/zone metadata absent. | P07/P14/P15; completeness and unit conversion; never convert simulated positions into real coordinates. |
| G16 / medium | End allows pending attendance and templates have no calendar availability guard. | Decide scheduling/assignment and completion guards with product requirements, not new undocumented status enums. |


## Step 7 updates

| Gap | Current disposition |
|---|---|
| G08 | Scoped conductor directory and administration are available. Fleet Manager write permissions and application integration remain open. |
| G09 | Template scheduling validates equal departures on shared weekdays and provides conductor assignment. Calendar lifecycle remains open. |
| G10 | Supported school switches are persisted and enforced at named endpoints. Individual overrides, category appPermissions and visibility projections remain open. |
| G14 | Management pagination/filtering and export retrieval are implemented. UI coordinate conversion, operational metadata and snapshot export consistency remain open. |

The detailed control-to-endpoint mapping is in mappings/school-dashboard.md. Unimplemented controls are rejected by the settings API and require future implementation before being treated as server-enforced permissions.

## Step 7.1 update to P04 / G10

School features, category application gates and individual overrides now use the existing schools.management_features JSONB column. The reserved overrides object is keyed by entity type, UUID and permission. Administrative PUT replaces one scoped override set and appends an audit record. GET /me/features resolves the caller's flags. This supersedes earlier statements describing overrides as planned. App-only controls and unresolved presentation behavior are listed in mappings/school-dashboard.md.

Step 8 narrows G04 and G16. Same-starter recovery is available on a matching 409 or through ongoing trips and roster reads. Pending remains unresolved at end. Late new attendance remains blocked pending approval of historical correction authority and audit rules. No calendar enforcement or completed edits were added.

Step 10 exposes [GPS state](gps-connectivity-contract.md). Client heartbeat adoption and display of independent stale and inactive states remain integration work.

[Server ETA](eta-contract.md)

Step 16 supersedes the local-only Parent findings and G07 default mismatch. G03 remains open for OTP delivery. No device acceptance claimed.

Step 17 implements local notifications and OTP verification. G03 still requires real SMS configuration and an approved delivery adapter. External background push remains unavailable.

[Step 18](../step-18-completion-report.md) verifies synthetic cross-role consistency. [Physical checks](../deferred-mobile-testing-checklist.md), real route configuration, production OTP delivery and guaranteed push remain open.
