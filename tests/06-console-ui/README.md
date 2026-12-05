# Section 6 - console client (Swing GUI)

Manual test evidence lives in this folder:

- `ui-freeze-repro.md` - how to reproduce the EDT freeze, why it
  happens, and what the fix would be.

Automated coverage: none - Swing UI testing was out of scope. The
client is a thin wrapper over the API, and everything it calls is
covered by the service-layer unit tests. All API contracts the client
uses (login, chats, messages, edit/delete, contacts, attachments) were
verified end-to-end with curl against a live server during the final
week.
