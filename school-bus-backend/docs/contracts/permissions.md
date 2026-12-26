# Backend permissions

Every protected operation uses the school in the bearer session and an active membership. A client-supplied identifier cannot select another school. When a user has multiple active memberships in one school, the effective role is school_admin, fleet_manager, conductor, then parent.

| Operation | School administrator | Fleet manager | Conductor | Parent |
|---|---|---|---|---|
| Account creation, resource create/update, guardian links | Own school | Denied | Denied | Denied |
| Demo reset | Designated demo school with confirmation | Denied | Denied | Denied |
| Operational catalogs | Own school | Own-school fleet, routes, stops, students and assignments | Assigned-bus templates and scoped snapshot | Linked-child snapshot |
| Start trip | Own school | Own school | Active template on currently assigned bus | Denied |
| Trip list, roster, attendance history, ETA, trip end, attendance and GPS, offline sync | Own school | Own school | Trips started by actor on a currently assigned bus | Child status and snapshot only |
| Fleet live and SSE | Own school | Own school | Assigned buses and own authorized ongoing trips | Active verified linked children on ongoing trips via SSE |
| Child status, stop selection, preferences | Denied | Denied | Denied | Active verified linked child. Stop writes require a child assignment and stop on the matching route. |
| Logout, identity, snapshot and inbox | Own session or recipient | Own session or recipient | Own session or recipient | Own session or recipient |

A current assignment is active, has begun, and has no end or ends in the future. A conductor who loses a bus assignment loses access to history for that bus. Trip handoff and expanded fleet management privileges need a product decision. There is no cross-school system role in the API.


## Step 7 management permission additions

| Operations | School administrator | Fleet manager | Conductor / parent |
|---|---|---|---|
| Master-data list/detail | Allowed | Allowed except guardian contacts and parent links | Denied |
| Master-data create/edit/archive/reorder/reassign | Allowed | Denied | Denied |
| Staff directory | Conductor, fleet and parent roles | Conductor and fleet roles | Denied |
| Conductor detail | Allowed | Allowed | Denied |
| Conductor edit/disable/reset | Allowed within scoped identity safeguards | Denied | Denied |
| School settings and feature controls | Allowed | Denied | Denied |
| Student import and school export | Allowed | Denied | Denied |

School feature switches can restrict permitted actions. They cannot grant a role additional authority. Feature-control access remains available to school administrators so disabled capabilities can be restored. Existing authenticated role and tenant checks apply before feature checks. Existing UI Fleet Manager write controls require an explicit future permission decision.

## Step 7.1 policy access

Only school_admin can read or change school configuration and entity override sets. All authenticated roles can read their own effective flags via GET /me/features. A parent must supply a verified active student_id. Entity IDs outside the acting school return 404 on administrative requests. Feature switches cannot activate accounts, grant roles or change membership scope. See business-rules.md for precedence.

POST /trips/{id}/heartbeat is restricted to the assigned conductor who started the ongoing trip with both GPS collection permissions.
