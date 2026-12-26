# Parent test access

The fixed-code flow is confined to the Node test runner with explicit opt-in, test mode and a loopback test database. Normal startup, the private Wi-Fi launcher and production deny both demo routes with 404. Debug-only synthetic identifiers are excluded from the Parent release source set. The demo challenge is rate limited, expires after five minutes and is consumed once. No SMS is sent.

## Six-digit parent challenges

POST /api/v1/auth/parent/request takes school_code and admission_number. POST /api/v1/auth/parent/verify takes school_code, challenge_id, otp and device_id. A configured delivery adapter is required. The only adapter currently supported is a callback installed inside the Node test runner in test mode against the loopback synthetic database. The service returns 503 when unavailable. The four-digit demo flow is separate.

One uniquely eligible verified parent with a registered phone is required. Multiple eligible accounts require school assistance. Unknown or ambiguous identities and suppressed resends receive opaque IDs without delivery. Per-IP limits are 10 requests and 30 verifications per minute. Per-phone limits within the school are one minute between sends and five sends per 15 minutes. Resending invalidates the preceding challenge. A code expires after five minutes or five attempts. The keyed hash binds the challenge, parent and code. The key is ephemeral so restarting requires a new challenge. Successful verification rechecks current membership and link, consumes the challenge and creates a seven-day session in one transaction. Attempts and consumption remain in otp_challenges and successful logins create an audit log. Codes and bearer values must never be logged.

