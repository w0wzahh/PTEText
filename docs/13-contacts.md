# Contacts

This is section 3 — your personal contacts list: add people by
username, give them nicknames, remove them. Owned by **@panahikamil2-png**.

Swagger tag: **Contacts**. Everything under `/api/contacts`.

## Where the code lives

`ContactController` is three endpoints and nothing else — session
checks come from the `@RequiresSession` aspect, so the controller just
reads `SessionContext.userId()` and hands off to `ContactService`. The
service uses `ContactRepository` and `UserRepository` (both in the
users database).

The `contacts` table has a composite primary key `(owner_id,
contact_id)` — no surrogate id — which is what makes the upsert
behavior below natural. There's also a `favorite` flag in the entity
and the DTO; there's no endpoint to toggle it yet, it's schema support
for a client feature.

## What each endpoint does

### List — `GET /api/contacts?sessionId=`

Your contacts, each as `{userId, username, displayName, nickname,
favorite}`. Nicknames are yours — only you see them. If a contact's
account was deleted they're silently skipped rather than showing up as
a broken row.

### Add — `POST /api/contacts`

Body: `{"sessionId","username","nickname"}` (nickname optional).

Adds by **username**, not user id — you type a person's name, not a
number you couldn't know. Returns **201** with the contact.

The upsert: if they're already in your list, re-adding **updates the
nickname** instead of erroring or duplicating. This is deliberate —
"add" and "rename" being the same operation means the UI doesn't need
a separate edit flow. Logs `CONTACT_ADDED`.

Validation: blank username → 400, unknown username → 400 ("No user
named X."), adding yourself → 400 ("You cannot add yourself.").

### Remove — `DELETE /api/contacts/{contactUserId}?sessionId=`

**204** if they were in your list. If they weren't, 400 ("That user is
not in your contacts.") — deleting something that doesn't exist is a
mistake worth surfacing, not silently succeeding.

## Design notes

Adding contacts does not require the other person's consent — it's a
one-way list, like a phone book. Being in someone's contacts doesn't
put you in theirs.

The composite key means `(alice, bob)` can exist once at the database
level, so a race or a double-click can't create duplicates even if the
service logic missed it.

## Errors you'll see

401 bad session (aspect). 400 blank/unknown username, adding yourself,
removing a non-contact. Always `{"error":"…"}`.

## Tests

`ContactServiceTest` — 9 tests: blank username rejected, unknown user
rejected, self-add rejected, a new contact is saved and audited,
re-adding updates the nickname (the upsert), list joins the user
details, deleted users are skipped in the list, remove deletes an
existing contact, remove rejects a missing one.

## How to try it

1. Log in as `alice`. `GET /api/contacts` — the seed gives you bob,
   carol, erin.
2. `POST` `{"sessionId":"…","username":"bob","nickname":"bobby"}` → 201.
3. Re-add with `"nickname":"bobster"` — same contact, updated nickname,
   still one row.
4. `POST` with `"username":"alice"` → 400.
5. `DELETE /api/contacts/5?sessionId=…` (erin) → 204. Repeat it → 400,
   she's not in your contacts anymore.
