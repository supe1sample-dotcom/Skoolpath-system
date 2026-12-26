# Step 12 completed

Step 11 began this change with 84 operations, 27 migrations, 29 tables, 29 tests and 7,507 main records. Schema and operation counts remain unchanged.

The [stream contract](contracts/realtime-contract.md) covers connection-local IDs, full state, refresh hints and REST recovery. Intermediate actions may coalesce. There is no durable replay, push or client implementation in this step. Actor-specific filtering needs independent queries. Polling uses the shared pool, bounded listeners and hashed change detection. No migration or configuration change.

Evidence in D:\bus\recovery\step12 includes regression.log (isolated npm test, 31 passed, zero failed, skipped or cancelled), main-before.json and main-after.json (identical record and constraint digests, all migration checksums verified), before.json and after.json (291 files and 134 directories identical). Four concurrent roles received snapshots in 277 ms with process RSS up 1,691,648 bytes. This is a single sample. Lifecycle tests cover rollback, marks, undo, completion, REST consistency, GPS expiry, progress and ETA. Oakridge covers session loss and assignment withdrawal. New tests cover management, notification creation/read, cleanup and reference ordering. Independent server processes recovered the active trip. All Step 12 gates passed.

Changed realtime.routes.js, shared/authorization.js, tests/{gps-connectivity,lifecycle,offline}.js, added tests/{realtime,realtime-ordering.test}.js, updated OpenAPI, realtime contract, four mappings, project indexes, map and status. Exact paths in inventories.

## Rollback

Stop the backend. From D:\bus in PowerShell, after backing up subsequent work, run

```powershell
Copy-Item -Path .\recovery\step12\copy\* -Destination . -Recurse -Force
Remove-Item -LiteralPath .\school-bus-backend\tests\realtime.js,.\school-bus-backend\tests\realtime-ordering.test.js,.\school-bus-backend\docs\step-12-completion-report.md
Set-Location school-bus-backend
npm test
```

Restart with npm start. No database restore required.
