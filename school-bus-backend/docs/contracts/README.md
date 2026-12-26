# Shared API contracts — Step 4

Reconciled 12 December 2026, Asia/Kolkata. This index covers the implemented backend and four application mappings. The completion report records validation limits.

| Reference | Use |
|---|---|
| [OpenAPI](openapi.yaml) | All 84 implemented method/path pairs, including 2 health operations and 1 SSE. Requests, responses, synthetic examples, roles, errors and tenant scope. JSON syntax is valid YAML 1.2. |
| [Data dictionary](data-dictionary.md) | 29 actual tables, 3 role projections, supported school Feature Management switches; column nullability/defaults, keys, constraints and API exposure. |
| [Business rules](business-rules.md) | Identity, auth/errors, lifecycle, attendance, offline queue, units, GPS and ETA. |
| [Permission matrix](permissions.md) | Server-side role and object scope. |
| [Realtime contract](realtime-contract.md) | Actual SSE snapshots and connection limitations. |
| [Planned operations](planned-endpoints.md) | Missing capabilities and their implemented foundations. |
| [Gap register](integration-gap-register.md) | Prioritized integration/security decisions and evidence. |
| [Conductor mapping](mappings/conductor.md) | Room/queue/GPS/trip mapping. |
| [Parent mapping](mappings/parent.md) | Children, tracking, preferences and authentication. |
| [Fleet mapping](mappings/fleet-manager.md) | Management, assignments, scheduling and telemetry. |
| [Dashboard mapping](mappings/school-dashboard.md) | TypeScript models, import/export and Feature Management. |
| [Completion report](../step-04-completion-report.md) | Validation, recovery, preservation and acceptance results. |
| [Step 6 report](../step-06-completion-report.md) | Authentication, isolation, SSE and regression evidence. |

Future agents: read this index, relevant mapping, business rules and the relevant OpenAPI operation/schema before coding. Consult only cited source symbols when a gap requires verification. Do not re-audit all five codebases. Changes to contracts must be checked against implementation and migrations, with explicit implemented/planned labels. Legacy DATABASE_SCHEMA.md and DATA_DICTIONARY.md predate later migrations and are not the Step 4 reference.

Paths in OpenAPI include `/api/v1`; server URL is the host origin. Health paths are outside that prefix. Local server address may change with DHCP. Synthetic example UUIDs illustrate shape, not reusable fixture identities. No actual credentials or bearer tokens are included.

Evidence and reproducible generation/validation scripts: `D:\bus\archives\setup\step-04-1`. Recovery location is recorded in the completion report. Runtime/application files, schema and main data are outside this change.

Step 7 implementation, validation, migration evidence and remaining integration boundaries are recorded in [the Step 7 report](../step-07-completion-report.md).

[GPS and connectivity](gps-connectivity-contract.md)

[Server ETA](eta-contract.md)
