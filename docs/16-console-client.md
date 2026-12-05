# Console client (Swing GUI)

Section 6, owned by Aditya (@KuroNeko951). Despite the name it's a Swing desktop
client, not a console app - the pivot happened mid-project and the name
stuck. Lives in `src/main/java/com/ptetext/client/gui/`, three files:
`ApiClient` (the HTTP layer), `LoginFrame`, `MainFrame`, plus
`ContactsDialog`.

## Running it

Double-click `scripts/run-client.bat`. It compiles, copies the
dependency jars once, and launches with javaw. Don't use
`mvn exec:java` for it - exec:java can kill the Swing window thread
when main() returns, which is why the bat exists. The client starts
the server itself if it isn't running (DevServer).

## What it does

- Login and register, with the status line showing server errors.
- Chat list on the left: groups tagged `(group)`, unread chats in bold
  with a count. Refreshes itself every 3 seconds.
- Message history with timestamps, `(edited)` markers, and the message
  id in front of each message.
- Send with Enter. Opening a chat marks it read.
- New DM and New Group pickers. Note that brand-new DMs require the
  person to be in your contacts first - that's a backend rule, not a
  client one. Add them in the Contacts dialog, then start the chat.
- Edit and delete your own messages by typing the message id into the
  dialog. Typing ids is clunky but it's visible and it works.
- Contacts dialog: add by username with optional nickname, remove,
  list with favorites.
- Attachments: upload with the paperclip, download and delete through
  the attachments dialog. Multipart is hand-built in ApiClient since
  java.net.http has no helper for it.
- Change password, logout. Logging out kills the session server-side.
- If the session expires mid-use (they last 12 hours), the client
  notices within one refresh tick and sends you back to login with a
  dialog instead of silently failing.

## Known limitations

Every HTTP call runs on Swing's event thread, so a hung server freezes
the window for the duration of the call. Invisible on localhost,
visible if the server is down - the full reproduction steps are in
`tests/06-console-ui/ui-freeze-repro.md`. Fixing it properly means
moving every call onto background threads with SwingWorker, which is a
rewrite we chose not to do the night before the demo.

## Security behavior worth knowing

The client is thin - all enforcement is server-side. If you type
`' OR '1'='1` into the login box, the server mocks you and the client
faithfully shows the mockery in the status line. Try it in the demo.
