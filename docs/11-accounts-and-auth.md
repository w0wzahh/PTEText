# Accounts & auth

Section 2. Registering, logging in, sessions, password changes and the
user directory. Owned by Emre (@w0wzahh). This was the first slice that got
built, and the other sections copy its shape, so most of what you see
here shows up again in the other docs.

Swagger tags: **Auth** and **Users**. Everything is under `/api/auth`
except the directory, which is `/api/users`.

## Structure

`AuthController` is thin. It takes the request, calls `AuthService`,
returns the result. `AuthService` has all the rules and talks to
`UserRepository` and `SessionRepository` (both on the users database)
plus `AuditLogger`. Hashing lives in `util/PasswordHasher.java` and
brute-force protection in `service/LoginThrottle.java`.

`register`, `login` and `GET /session/{token}` are public, for obvious
reasons. `logout` and `change-password` have `@RequiresSession` so the
aspect checks the token first (see docs/15).

## Endpoints

**Register** - `POST /register` with `{"username","password","displayName"}`.
Username must be non-blank and unique, password at least 8 characters.
The insert goes through the `sp_register_user` stored procedure instead
of a plain JPA save because the assignment requires procedure usage.
Returns 201, writes a `REGISTER` audit row.

**Login** - `POST /login` with `{"username","password"}`. Returns
`{"sessionId","user":{...}}`. The token is a UUID valid for 12 hours,
created through `sp_open_session`. Wrong password and unknown username
both return the same 401 so you can't probe which usernames exist.
Failed logins write `LOGIN_FAILED` rows, successful ones write `LOGIN`.
Each login also runs `sp_cleanup_expired_sessions` first so dead rows
don't pile up.

**Throttle** - `LoginThrottle` counts failures per username. 5 failures
in 60 seconds locks the account for 30 seconds, and while it's locked
even the right password is rejected. Keys are case-insensitive, a
successful login resets the counter, and failures outside the window
don't count. Locked attempts write `LOGIN_LOCKED`.

**Logout** - `POST /logout` with `{"sessionId"}`. Sets `is_valid` to 0.
The token is dead from that point on.

**Change password** - `POST /change-password` with
`{"sessionId","currentPassword","newPassword"}`. Requires the correct
current password. Stores the new hash as BCrypt, writes
`PASSWORD_CHANGED`, and invalidates your *other* sessions. The session
you're using stays valid. (It didn't originally - that was a bug we
fixed the day before the deadline.)

**Check a token** - `GET /session/{token}` returns the user id if valid,
401 if not. Public so a client can decide whether to show the login
screen.

**User directory** - `GET /api/users?sessionId=` returns everyone as
`UserDto`s. No hashes or salts ever leave the service layer. The
contacts screen and the group picker read from this.

## Password hashing

The seed data predates BCrypt, so the database still has old
`SHA-256(salt:password)` rows in it. `PasswordHasher` verifies both
formats and upgrades transparently: when someone with a legacy hash
logs in or changes their password, the row gets rewritten as BCrypt.
We never had to migrate the seed data by hand. New passwords are always
BCrypt.

## Tests

- `AuthServiceTest` - 10 tests: registration validation, the procedure
  gets called, wrong-password login returns empty and audits, login
  creates the session, change-password rejects the wrong current
  password, locks after five failures.
- `LoginThrottleTest` - 7 tests: locks at the max, four failures don't
  lock, success clears the count, the lock expires, case-insensitivity,
  old failures don't count.
- `PasswordHasherTest` - 15 tests for both formats and the upgrade path.
- `AuditLoggerTest` - 2 tests, shared with section 5: the procedure is
  called correctly, and a database failure never propagates.

All Mockito, no database needed. `mvn test` runs everything.

## Trying it by hand

1. Register `{"username":"demo","password":"password123","displayName":"Demo User"}` → 201.
2. Log in with the wrong password 5 times fast, then try the right one.
   You should get locked out (`LOGIN_LOCKED` in `ptetext_system.activity_log`).
3. Wait 30 seconds, log in, keep the `sessionId`.
4. `GET /api/auth/session/{token}` → your user id.
5. Change the password and log in with the new one. In phpMyAdmin the
   hash starts with `$2a$`.
6. Log out, reuse the token → 401.
