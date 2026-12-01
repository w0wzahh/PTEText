# Activity log

This is section 5 — the audit trail: every meaningful action in the app
writes a row to `ptetext_system.activity_log`, and this endpoint lets
you look at it. Owned by **@leylamova1404-bit**.

Swagger tag: **Activity Log**. One endpoint: `GET /api/logs`.

## Two halves, and they're split across the team

Writing logs isn't this section's job — that's `service/AuditLogger`,
which every other slice calls when something completes (`REGISTER`,
`LOGIN`, `LOGIN_FAILED`, `LOGIN_LOCKED`, `LOGOUT`, `PASSWORD_CHANGED`,
`MESSAGE_SENT`, `MESSAGE_EDITED`, `MESSAGE_DELETED`, `GROUP_CREATED`,
`CONTACT_ADDED`, `ATTACHMENT_ADDED`, `ATTACHMENT_DELETED`).

This section is the **reading** half: exposing the log over HTTP.

## Writing — how AuditLogger works

Worth understanding even though it's shared infrastructure, because
it's the unusual part. `AuditLogger.log(userId, action, details)` calls
`sp_log_action` in `ptetext_system` through a `StoredProcedureQuery` —
procedure call #4 of the assignment, and the only one that crosses
databases: the caller is usually inside a users- or chat-transaction,
but the row lands in system.

It's deliberately fire-and-forget. If the system database is down, the
warning is printed and the exception is swallowed — an audit failure
must never break a login or lose a message. There's a test pinning
this behavior (`logNeverThrowsOnDatabaseFailure`), because it's the
kind of thing someone would "fix" into a bug.

## Reading — `GET /api/logs?sessionId=`

The 10 most recent rows, newest first (`findTop10ByOrderByLogIdDesc`).
Each row: log id, user id, action, details, timestamp. Session-gated
like everything else.

It's intentionally simple — ten rows, no filters. Enough to demo the
third database doing something real, which is what this section was for.

## Design notes

The log is why `ptetext_system` exists as a separate database at all.
User data, chat data, and operational data have different shapes and
different lifetimes — you can truncate or archive the log without
touching anything users care about.

Every mutating endpoint in the app should leave a row. When reviewing
PRs we check for the `audit.log` call the same way we check for the
session gate.

## Errors you'll see

401 for a bad session. That's it — there's no input to validate.

## Tests

`AuditLoggerTest` — 2 tests: the stored procedure is invoked with the
right parameters, and database failure never propagates.

`LogControllerTest` — 2 tests: the endpoint returns what the repository
returns, and the query used is the top-10-newest one.

## How to try it

1. Do anything — log in, send a message, add a contact.
2. `GET /api/logs?sessionId=…` — your actions are the top rows.
3. Compare with phpMyAdmin: `SELECT * FROM ptetext_system.activity_log
   ORDER BY log_id DESC` — same rows.
4. Bonus: fail a login 5 times and watch `LOGIN_FAILED` ×5 then
   `LOGIN_LOCKED` appear.
