# Local demo only. The regular backend settings are unchanged when this process stops.
$ErrorActionPreference = 'Stop'
$address = Get-NetIPAddress -AddressFamily IPv4 -InterfaceAlias 'Wi-Fi' | Where-Object {
    $_.AddressState -eq 'Preferred' -and $_.IPAddress -match '^(192\.168\.|10\.|172\.(1[6-9]|2[0-9]|3[01])\.)'
} | Select-Object -First 1 -ExpandProperty IPAddress
if (!$address) { throw 'Connect to private Wi-Fi before starting the demo.' }
if ($env:NODE_ENV -eq 'production') { throw 'Demo login is disabled in production.' }
$oldHost = $env:HOST
$oldFlag = $env:ENABLE_OAKRIDGE_DEMO_OTP
Push-Location $PSScriptRoot
try {
    $env:HOST = $address
    $env:ENABLE_OAKRIDGE_DEMO_OTP = 'false'
    node src/server.js
} finally {
    $env:HOST = $oldHost
    $env:ENABLE_OAKRIDGE_DEMO_OTP = $oldFlag
    Pop-Location
}
