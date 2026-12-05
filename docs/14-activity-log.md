# Activity log

Section 5, owned by Leyla (@leylamova1404-bit). Every sensitive action in the app writes a
row to `ptetext_system.activity_log`: logins, failed logins, lockouts,
registrations, password changes, messages sent, edits, deletes, group
creation, contact adds.

## The split

Writing is centralized in `AuditLogger`, which is a shared service any
slice can call. It invokes the `sp_log_action` stored procedure. Reading
is Leyla's part: `LogController` exposes `GET /api/logs?sessionId=`
which returns the most recent rows for the operations side of things.

The write side is deliberately fire-and-forget. If the system database
is down, the warning goes to stderr and the request carries on. Audit
logging must never take the actual feature down with it — a login that
works should not fail because the log table is unreachable. There's a
test that pins this behavior so nobody "fixes" it later.

## What's in a row

user id (nullable, since failed logins often have no user), action
string like `LOGIN_FAILED` or `MESSAGE_SENT`, a details field capped at
255 characters, and a timestamp.

## Why it matters for the demo

The activity log is the easiest way to show the security features
working. Lock yourself out on purpose, then open the log in phpMyAdmin
or through the endpoint: `LOGIN_FAILED` five times, then `LOGIN_LOCKED`.
It's visible proof the throttle does something.

## Tests

`AuditLoggerTest` — 2 tests: the procedure is called with the right
parameters, and a database failure never propagates to the caller.
