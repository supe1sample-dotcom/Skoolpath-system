# Step 21 | SkoolPath Server Control

14 December 2026. Local verification only. No deployment.

## Baseline and controls

The SHA-256 recovery comparison covered 42 files before edits. All 33 backend source files still matched after testing. The earlier Wi-Fi process exposed Express and predated Step 20. Its executable, exact server entry, start time, parent project launcher, Wi-Fi listener and both health responses identified PID 7968. With zero ongoing trips and no accepted HTTP connections, the operator forcibly stopped that verified idle process once. It lacked the managed shutdown channel. The panel itself never kills external processes.

The [controller](../../../server-control/README.md) now follows the existing private Wi-Fi selection for wildcard settings, falls back to loopback and disables demo OTP. Listener enumeration avoids Windows TCP refusal delays. A detached hidden child survives the helper and window. The named pipe and per-instance stop request reuse the backend shutdown handler.

## Evidence

Local evidence is under D:/bus/recovery/step21.

- verified.txt and legacy.txt record recovery verification and legacy exit. Starting against PID 7968 returned external status and kept one listener. A helper-only invalid database port blocked startup while PostgreSQL stayed running.
- ui.txt records shortcut launch, ON, duplicate start and close/reopen with PID 15420 unchanged. cycle.txt records OFF, no owner or listener, healthy database and running PostgreSQL service. exit.txt records the deliberate idle exit of managed PID 9392, the unexpected-exit warning and restart.
- sse.txt records two connected loopback clients receiving state frames and clean EOF on managed OFF. The test used the actual realtime handler and shutdown path with synthetic authentication and empty projections on a companion loopback listener. Live authenticated sessions and in-flight write transactions were not exercised.
- final.txt records one Wi-Fi listener, PID 6152, both health checks, nosniff and absent Express disclosure. The panel displayed 192.168.29.55 and http://192.168.29.55:3000/api/v1. The current user Programs shortcut launched successfully and Get-StartApps found its exact name. Interactive search ranking and visibility could not be confirmed through desktop automation.
- Before and after application SHA-256 aggregates matched across 20,332 files. Read-only main database manifests matched for all 29 application tables, constraints and 27 migration checksums. No application, schema, record, firewall or power changes were made. Step 20 deployment blockers still apply.

## Rollback

Use Turn OFF and wait for OFFLINE and listener release. Close the panel. Restore Control.mjs and README.md from recovery/step21/server-control, the map and status from the recovery root and configuration-index.md to project-docs. Remove only this new report if reverting documentation. Preserve later changes. The existing shortcut and backend files need no restoration. Leave PostgreSQL running. Do not reintroduce the outdated process. The earlier controller had Windows launch and listener detection issues, so leave it offline until revalidated.
