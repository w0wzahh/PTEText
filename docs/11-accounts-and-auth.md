# Accounts & auth

This is section 2 — registering, logging in, sessions, changing your
password, and the user directory. Owned by **@w0wzahh**. It's also the
reference implementation every other slice was told to copy, so if
something here looks familiar, that's why.

Swagger tag: **Auth** (+ **Users** for the directory). Everything below
is under `/api/auth` except where noted.

## Where the code lives

`AuthController` is thin — it passes the request to `AuthService` and
shapes the response. `AuthService` is where the rules are. It talks to
`UserRepository` and `SessionRepository` (both in the users database),
plus `AuditLogger` for the paper trail.

Two helpers sit next to it:

- `util/PasswordHasher.java` — hashing and verification
- `service/LoginThrottle.java` — brute-force protection

## What's public and what isn't

`register`, `login` and `GET /session/{token}` are open — you obviously
can't require a session to log in. `logout` and `change-password` carry
`@RequiresSession`, so the aspect checks the token before the method
even runs (see [docs/15](15-session-auth-aspect.md)).

## What each endpoint does

### Register — `POST /register`

Body: `{"username","password","displayName"}`.

Username has to be non-blank and unique, password at least 8 characters.
The insert goes through the `sp_register_user` stored procedure, not a
plain JPA save — one of the assignment's required procedure calls.
Returns **201** with the new user. Logs `REGISTER`.

### Log in — `POST /login`

Body: `{"username","password"}`.

On success you get `{"sessionId","user":{...}}` — the session token is
a UUID, valid for **12 hours**, created through `sp_open_session`
(procedure call #2). Wrong password or unknown user returns the same
`401` either way, so you can't probe which usernames exist. Failed
attempts log `LOGIN_FAILED`, successful ones log `LOGIN`.

Every login also runs `sp_cleanup_expired_sessions` first, so dead
sessions don't pile up (procedure #3).

### The throttle

`LoginThrottle` counts failures per username: **5 failures inside 60
seconds locks the account for 30 seconds**. While locked, even the
correct password is rejected — that's the point. Keys are
case-insensitive (`Alice` and `alice` share a counter), a successful
login resets the count, and failures older than the window don't count.
Locked logins log `LOGIN_LOCKED`.

### Log out — `POST /logout`

Body: `{"sessionId"}`. Flips `is_valid` to 0. The token is dead
immediately — same request with it afterwards gets a 401. Logs `LOGOUT`.

### Change password — `POST /change-password`

Body: `{"sessionId","currentPassword","newPassword"}`.

Needs the session (aspect) and the correct current password. The new
hash is stored with BCrypt and the change is audited
(`PASSWORD_CHANGED`). Your existing session survives — you're not
kicked out.

### Check a token — `GET /session/{token}`

Returns the user id if the token is valid, 401 otherwise. Public,
because it's how a client figures out whether to show the login screen.

### User directory — `GET /api/users?sessionId=`

Everyone registered, as `UserDto`s (no hashes, no salts — entities
never leave the service layer). Session-gated. This is what the
contacts UI and the group-creation picker would read from.

## Password hashing, and the legacy mess

The seed data was written before BCrypt landed, so the database still
carries old `SHA-256(salt:password)` rows. `PasswordHasher` handles
both formats and — the nice part — **upgrades transparently**: when
someone with a legacy hash logs in successfully, or changes their
password, the row is rewritten as BCrypt. Nobody had to migrate the
seed data by hand.

New passwords are always BCrypt.

## Design notes

The "same 401 for unknown user vs wrong password" thing is deliberate.
So is auditing failed logins — if someone hammers the login endpoint,
`LOGIN_FAILED` rows are the evidence (and the activity-log section
exposes them).

Sessions are validated in one place (`AuthService.validateSession`),
and since the aspect landed, controllers don't even call that directly
anymore.

## Errors you'll see

401 for a bad session, bad credentials, or a locked account. 400 for
blank usernames, short passwords, wrong current password, duplicate
username. Always `{"error":"…"}`.

## Tests

`AuthServiceTest` — 10 tests: register validation (blank/short/taken),
register goes through the procedure and audits, wrong-password login
returns empty and audits, successful login creates the session via the
procedure, change-password needs a valid session, rejects the wrong
current password, stores BCrypt, and locks after five failures.

`LoginThrottleTest` — 7 tests: not locked initially, locks at the max,
four failures don't lock, success clears the count, the lock expires,
case-insensitive keys, old failures outside the window don't count.

`PasswordHasherTest` — 15 tests covering both hash formats, the legacy
verification path, and the upgrade logic.

`AuditLoggerTest` — 2 tests, technically shared with section 5: the
procedure is called with the right parameters, and a database failure
never propagates — logging must not take the app down.

All Mockito unit tests, no database needed. `mvn test` runs everything.

## How to try it

1. Register `{"username":"demo","password":"password123","displayName":"Demo User"}` → 201.
2. Log in with the wrong password 5 times fast, then try the right one —
   you should get locked out (`LOGIN_LOCKED` in `ptetext_system.activity_log`).
3. Wait 30 seconds, log in properly, keep the `sessionId`.
4. `GET /api/auth/session/{that token}` → your user id.
5. Change password, log in with the new one. In phpMyAdmin the hash
   starts with `$2a$` — BCrypt.
6. Log out, then reuse the token → 401.
