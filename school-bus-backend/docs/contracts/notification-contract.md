# Parent notifications

Trip start, fresh approach ETA and attendance commit notification rows in the same school transaction. A unique recipient key identifies each start or approach by trip and student. The approach threshold uses the selected or assigned stop and defaults to five minutes. Attendance keys use the original client event UUID. An undo preserves the prior row and adds an explicit pending correction in the original category for recipients who received the original, subject to current permissions and preferences. Re-marking produces a separate event. No migration or new category is required.

GET /notifications and GET /me/snapshot expose up to 100 current recipient rows. PATCH /notifications/{id}/read retains the first read timestamp. A withdrawn child link blocks parent access without deleting history. PATCH /me/children/{id}/notification-preferences takes boolean category flags and a positive integer near_stop_minutes. Disabled categories affect future generation and local presentation.

Authenticated /events emits a refresh frame containing the notifications key when the visible inbox changes. This is an invalidation signal, not proof of presentation. Reconnects fetch canonical rows. Android uses the trip_updates channel and opens the inbox. Presentation requires notification permission and an active app refresh. Read and already presented IDs are suppressed. No external push provider is configured. No delivery receipt or device token is manufactured. Disconnected applications recover persisted rows on their next refresh.


Approach alerts use the same stop as the parent status projection. If the selected route stop is missing from the active trip progress, use the roster assignment.
