# Fleet Manager access

Administrators with staff management enabled use POST /api/v1/users with role fleet_manager, full_name, phone_number and an optional password for manual setup. Excel requires the password. The response includes display_code. Legacy hashes remain unusable until explicit setup via POST /api/v1/fleet-managers/{id}/reset-credential with password. Use the user UUID in the path. Shared identity edits are rejected. Password replacement, phone changes and deactivation revoke school sessions.

Sign in via POST /api/v1/auth/login with school_code, staff_code (the fm- ID), role fleet_manager, password and device_id. An active school, user and unambiguous active membership with fleet_password_enabled are required. SMS and demo codes cannot sign in. Phone numbers remain administrative contacts.

See [transition and recovery](../../../../documentation/project-docs/authentication-001-005.md).
