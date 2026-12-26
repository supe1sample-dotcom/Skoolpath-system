# Step 13 completed

Started with Step 12, 84 operations, 29 application tables, 27 migrations, 31 tests and 7,507 main records. Added two admin operations for destination selection and dashboard configuration using existing school JSON and audit logic. No migration. 86 operations. All Step 13 gates passed for the tested workflows.

## Implementation and evidence

[Application mapping](contracts/mappings/school-dashboard.md) covers authenticated hydration, writes, monitoring, policies and recovery. Existing React routes and design remain with collapsible management controls. The existing dashboard uses same-origin /api/v1 via Vite on loopback port 5173. Configure BACKEND_URL to point at the API origin, default http://192.168.29.55:3000, and DASHBOARD_PORT for the development server. A deployed build requires a same-origin reverse proxy. HTTP is local development only.

Evidence in D:\bus\recovery\step13 includes before.json and after.json with exact changes to dashboard pages, stores, components, types, package and Vite configuration, backend management, ETA projection, tests, contracts and indexes. The 350 protected file/directory entries matched. Main database digests matched exactly including 27 verified checksums. Backend npm test passed 31, zero failed or skipped. npm dependency resolution hit optional esbuild peer conflict. Bun frozen lock installed 227 packages. No dependency upgrades. npm run lint and npm run build succeeded. Build output in app files/school-web/dist.

Run node recovery/step13/browser.mjs from D:\bus with local Edge and the recovery playwright-core install. It uses isolated synthetic credentials and writes only to the test database. browser.log records Vite startup, non-admin rejection, login and restore, page navigation, bus and route forms, duration, stop and destination, API client CRUD, guardian and assignment import, export download, policy and override, active GPS marker, fresh school ETA, attendance, disconnect, REST restoration, completion, isolation and logout. Some writes ran through the browser API module directly. No exhaustive visual comparison. Production deployment was not tested.

## Limitations and rollback

The 34 known first-stop gaps and real destination IDs remain unconfigured. No fabricated values. Schematic map uses local coordinates. Browser session storage lasts one tab session. Administrator profile is read-only. Password email reset is unavailable. Composite writes can partially commit and require checking records after errors. Ambiguous labels require explicit assignment. Local operational records remain untouched.

Stop Vite and the backend, preserve later work, then run from D:\bus in PowerShell

```powershell
Copy-Item -Path .\recovery\step13\copy\* -Destination . -Recurse -Force
Remove-Item -LiteralPath '.\app files\school-web\src\components\TransportSettings.tsx','.\app files\school-web\src\store\management.ts','.\school-bus-backend\docs\step-13-completion-report.md'
Set-Location school-bus-backend
npm test
```

Rebuild the restored dashboard before serving it. Leave audit and historical data intact. Earlier ETA code ignores dashboard destination overrides.
