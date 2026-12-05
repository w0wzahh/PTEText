# Contacts

Section 3, owned by Kamil (@panahikamil2-png). A per-user contact list with optional
nicknames. Swagger tag: **Contacts**, under `/api/contacts`.

This one has some history. Kamil built it on a branch that drifted too
far behind main to merge, so it got re-implemented on top of the current
codebase following his design. His original work is still in the git
history.

## Endpoints

- `GET /api/contacts?sessionId=` — your contacts, each with userId,
  username, displayName, nickname and favorite.
- `POST /api/contacts` — body `{"sessionId","username","nickname"}`.
  Nickname is optional. Returns 201.
- `DELETE /api/contacts/{userId}?sessionId=` — removes them, 204.

## Behavior worth knowing

Adding someone who is already in your list doesn't error out. It
updates the nickname instead. The composite key (owner + contact) in
the database makes duplicates impossible anyway, so an upsert was the
sensible choice over a confusing error.

You can't add yourself, and adding a username that doesn't exist gives
a 400 saying so. Adding writes a `CONTACT_ADDED` audit row.

The list is per owner. Alice having Bob as a contact doesn't mean Bob
has Alice. If a contact gets deleted from the users table they're just
skipped in the list rather than crashing it.

Contacts gate new direct chats: you can only start a DM with someone in
your contacts. Existing chats keep working regardless - removing someone
doesn't erase your history with them, it just stops new ones.

## Tests

`ContactServiceTest` — 9 tests: blank username rejected, unknown user
rejected, adding yourself rejected, a normal add saves and writes the
audit row, re-adding updates the nickname, the list joins the user
details correctly, deleted users get skipped, remove works. All Mockito.

## Trying it

1. `POST /api/contacts` with `{"sessionId":"...","username":"bob","nickname":"Bobby"}` → 201.
2. Same call again with a different nickname → still 201, nickname updated.
3. `GET /api/contacts` → Bob shows up as "Bobby".
4. In the Swing client there's a Contacts button on the toolbar that
   does all of this in a dialog.
