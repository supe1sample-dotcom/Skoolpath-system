# STEP 3 — COMPLETED

Verified 12 December 2026 (Asia/Calcutta). LAN enablement and laptop-side verification succeeded. The user explicitly confirmed both health URLs worked on a physical smartphone on the same trusted Wi-Fi.

## Network and runtime

- Wi-Fi: 192.168.29.55/24; subnet 192.168.29.0/24; gateway 192.168.29.1; Windows profile Private. DHCP remains unchanged.
- Current backend: 0.0.0.0:3000. Existing HOST support was reused; only HOST changed from 127.0.0.1 to 0.0.0.0. PORT remains 3000.
- PostgreSQL: 127.0.0.1:5432 only. No database/network configuration changes.
- API: http://192.168.29.55:3000/api/v1
- Health: http://192.168.29.55:3000/health and http://192.168.29.55:3000/health/database
- Both health endpoints return 200 through both localhost and the Wi-Fi IP.

## Recovery and changes

Recovery: `D:\bus\recovery\step-03-20261212-021719`. Backed up api.js, .env (credential ACL preserved), and local-development-setup.md. Preflight evidence is also saved there. No project/dependency copy was made.

Modified src/api.js to sanitize database errors, including per-event /sync failures. Known constraint errors retain their 400/409 statuses with generic messages; unexpected failures return a generic server error. Authentication, school context, SSE, routes and database logic remain intact. Added tests/network-errors.test.js. Updated this documentation and the local setup guide.

No CORS middleware, static hosting or debugging routes were found in the inspected app/router. No CORS access was added. Health responses reveal only service availability. API authentication validates session and active school membership; database transactions use the authenticated school context. The existing school-isolation tests passed. No credentials or stack traces appear in the checked responses. This targeted review does not certify all authorization paths.

## Firewall configuration

The session is not elevated; initial inspection returned Access denied. The user ran the prepared script in Administrator PowerShell. The dedicated rule was then created and verified from its ActiveStore export. All three firewall profiles are enabled with default inbound Block. HOST was enabled only after reviewing that evidence.

The user completed this command in **Administrator PowerShell** (do not rerun while the named rule exists):

```powershell
powershell.exe -NoProfile -ExecutionPolicy RemoteSigned -File "D:\bus\setup\step-03\enable-firewall.ps1"
```

The script checks the current Private Wi-Fi address, saves relevant firewall state to recovery, and stops on potentially broader matching allow rules. It does not alter existing rules or change network profiles. If checks pass it creates `SkoolPath Backend - Local WiFi TCP 3000`: enabled inbound TCP 3000, Allow, Private only, remote 192.168.29.0/24, interface Wi-Fi, standalone Node executable, edge traversal Block. Effective-rule evidence is saved as setup\step-03\firewall-after.xml. A conflict needs review and specific authorization before changing any existing rule. No existing firewall rules were modified.

## Verification and preservation

- Existing suite plus regression: 18 passed, 0 failed, 0 skipped. Runner forces school_bus_tracking_test. No migrations ran.
- Localhost and Wi-Fi /health and /health/database: 200; absent and invalid bearer tokens on /api/v1/me: 401 through both addresses.
- Wi-Fi TCP 3000 reachability confirmed by real successful HTTP responses.
- All 287 application hashes match the Step 2 manifest; no application edits.
- No main application data or schema write operations performed. Test suite changes synthetic test records only. Main data/schema were not independently re-digested in this step.
- LAN stability: five samples over approximately 71.5 seconds (sampling overhead), both Wi-Fi health endpoints 200 at every sample, same backend PID 21828, empty stderr. Backend working set 46.6 to 42.2 MiB (range 42.2–47.2); PostgreSQL aggregate working set 20.9–21.9 MiB. No significant memory growth or unexpected termination. These are approximate working-set measurements, not total committed memory. Evidence: setup\step-03\stability.json. Earlier localhost-only samples are retained separately in stability-localhost.json.
- No tunnels, router changes, public hosting, PostgreSQL firewall opening, new dependencies, power changes or automatic backend startup were configured.

Evidence directory: `D:\bus\setup\step-03` (preflight.json, http-checks.json, tests.log, application-preservation.json, listeners.json, stability.json, backend logs, verification and administrator scripts). The user ran the elevated inspection; firewall snapshots are saved in recovery. The first run conservatively flagged 18 Windows package rules. Inspection confirmed package SID restrictions exclude standalone Node; the script was corrected to account for these. No existing rules were changed. The second elevated run created the dedicated rule; its effective settings were reviewed and matched every requested restriction.

## Acceptance criteria

| Criterion | Result |
| --- | --- |
| AC-01 | PASS: file recovery and elevated firewall snapshot complete |
| AC-02 | PASS |
| AC-03 | PASS: 0.0.0.0:3000 |
| AC-04 | PASS |
| AC-05 | PASS |
| AC-06 | PASS: effective rule export verified |
| AC-07 | PASS |
| AC-08 | PASS on localhost and Wi-Fi |
| AC-09 | PASS: 18/18 |
| AC-10 | PASS: user confirmed both expected phone responses |
| AC-11 | PASS: five successful LAN samples over ~71.5 seconds |
| AC-12 | PASS: no public exposure configured |
| AC-13 | PASS: 287 matching hashes |
| AC-14 | PASS by operation scope: no main/schema writes; synthetic test records changed as authorized |
| AC-15 | PASS: current state, blocker and rollback documented |

## Smartphone procedure and limitations

User confirmation: "Both worked: server running and database connected". This is user-observed physical-device evidence, not direct automated phone control. To repeat, connect a physical phone to the same trusted Wi-Fi. Open http://192.168.29.55:3000/health and http://192.168.29.55:3000/health/database in its browser and report displayed results (expected status ok, server running / database connected). Laptop self-access does not establish remote reachability. Remote PostgreSQL port rejection is not tested; no suitable authorized device is available.

If unavailable, check current IP/profile/firewall/listener, same SSID, guest/client isolation and VPN interference. Do not weaken firewall restrictions. DHCP can change the IP after reconnection/reboot; future apps must configure their backend URL. Only synthetic data may traverse local HTTP. No Step 4 work started.

## Exact rollback

Stop only this backend, first verifying its listener PID and executable:

```powershell
$backendPid = (Get-NetTCPConnection -State Listen -LocalPort 3000).OwningProcess
Get-CimInstance Win32_Process -Filter "ProcessId=$backendPid" | Select-Object ExecutablePath,CommandLine
# Continue only for the standalone Node running this backend's src/server.js.
Stop-Process -Id $backendPid
$recovery = 'D:\bus\recovery\step-03-20261212-021719'
Copy-Item -LiteralPath "$recovery\api.js" -Destination 'D:\bus\school-bus-backend\src\api.js' -Force
Copy-Item -LiteralPath "$recovery\.env" -Destination 'D:\bus\school-bus-backend\.env' -Force
Copy-Item -LiteralPath "$recovery\local-development-setup.md" -Destination 'D:\bus\school-bus-backend\docs\local-development-setup.md' -Force
Remove-Item -LiteralPath 'D:\bus\school-bus-backend\tests\network-errors.test.js'
Set-Location 'D:\bus\school-bus-backend'
& 'C:\Users\HP\AppData\Local\SchoolBusTools\node-v24.22.3-win-x64\node.exe' src/server.js
```

Restoring api.js also restores its prior error-disclosure behavior; retain the sanitization fix if only reversing LAN access. The regression test must be removed if reverting that exported helper. Retain evidence/report for history. No database restore is needed or authorized.

If the administrator script subsequently creates the dedicated rule, remove only that new rule in Administrator PowerShell:

```powershell
Remove-NetFirewallRule -Name 'SkoolPath Backend - Local WiFi TCP 3000'
```

Verify restored listener is 127.0.0.1:3000 and both localhost health endpoints return 200. PostgreSQL must remain 127.0.0.1:5432.
