# Attachments

This is section 7 — uploading real files into conversations, finding
them again, downloading them back, and deleting them. Owned by
**@Doomsdaysfall**.

Swagger tag: **Attachment**. Everything under `/api/attachment`.

## Where the code lives

`AttachmentController` handles HTTP, `AttachmentService` does the work.
Metadata rows live in `ptetext_system.attachments` (that's why writes
use `@Transactional("systemTransactionManager")`), the actual bytes go
to `data/uploads/` on disk — the path comes from `ptetext.upload-dir`
in `application.properties`, and the folder is created on startup if
it's missing.

Files on disk are renamed to `UUID + extension`, so two people
uploading `notes.txt` never collide, and the original name only exists
in the database row.

## Upload — `POST /fileUpload/{conversationId}`

Multipart form: `sessionId` + `file`.

You have to be a member of the conversation. The flow is two steps:
`ChatService.sendAttachment` creates the chat message first (that's
what shows up in the conversation), then `AttachmentService` writes the
bytes and inserts the metadata row pointing at that message. Returns
**201** with the `messageId`. Logs `ATTACHMENT_ADDED`.

Rules enforced at the door:

- extension whitelist: `txt png jpeg jpg rar zip pdf gif docx`
- Spring rejects anything over **15 MB** (per-file) / 25 MB (per-request)
  before the controller even runs — you get a clean 413
- a file with no detectable mime type is stored as
  `application/octet-stream` instead of blowing up

Failure handling matters here because there are two writes (message +
metadata) plus the file itself: if the metadata insert fails, the
stored file is deleted so it doesn't orphan; if the whole upload fails,
the chat message is soft-deleted again so you don't get a ghost message
with no attachment.

## Finding attachments — the four GETs

- `GET /findFileByName/{fileName}?sessionId=`
- `GET /findFileByAttachmentId/{id}?sessionId=`
- `GET /findFileByMessageId/{id}?sessionId=`
- `GET /findFileByUploaderId/{userId}?sessionId=`

Metadata lookups. Names aren't unique, so the by-name query takes the
first match (`LIMIT 1` — two people can both upload `notes.txt` and
this must not explode). A miss throws `NoFileFoundException` → 400.

## Download — `POST /filedownload/{conversationId}`

Body: `{"searchType","input","sessionId"}` where searchType is
`messageId`, `attachmentId` or `fileName`.

You must be a **member of the conversation in the path** — the id isn't
decorative, it's the authorization check. Without it anyone logged in
could enumerate attachment ids and pull other people's files.

The response is the raw bytes with `Content-Disposition` set to the
original filename and the real mime type, so browsers save it properly.
`stored_path` is resolved inside the upload dir and the normalized
result must still start with the base directory — a row containing
`../../` gets rejected instead of reading arbitrary files off the
server.

## Delete — `DELETE /fileDeletion/{attachmentId}?sessionId=`

**Owner only** — the row's `uploader_id` has to be you, otherwise 400
("You can only delete your own attachments."). The physical file is
deleted best-effort first, then the row is always removed: a missing or
unreadable file must not trap the metadata forever. Logs
`ATTACHMENT_DELETED`. **204** on success.

## Design notes

Ids come as strings in the download body, so `Long.parseLong` failures
are caught and turned into a 400 ("Invalid id: abc") instead of a 500.

Uploading through `ChatService` means attachments are just messages
with extra data — they show up in history, they respect membership,
and read receipts treat them like anything else. Nothing special had
to be invented.

## Errors you'll see

401 bad session. 400 not a member, not your file, disallowed extension,
blank name, nothing found, invalid id, traversal attempt. 413 file too
big. Always `{"error":"…"}` except the 413, which is Spring's.

## Tests

`AttachmentServiceTest` — 17 tests: all four finders hit and miss;
upload stores the file and audits; a failed write throws; a failed
metadata insert deletes the stored file (no orphans); download returns
the resource; traversal in `stored_path` is rejected; non-numeric ids
are rejected; delete removes file and row, still removes the row when
the file is already gone, and refuses non-owners.

`AttachmentControllerTest` — 4 tests: the extension whitelist blocks
bad types, blank file names are rejected, and the upload wiring calls
the services in the right order.

## How to try it

1. Log in as `alice`, keep the session id.
2. In Swagger, `POST /api/attachment/fileUpload/1` with a small `.txt`.
   You get a `messageId` back, and the file lands in `data/uploads/`
   under a UUID name.
3. `GET /api/chat/1/messages` — the attachment message is there.
4. Download it: `POST /filedownload/1` with
   `{"searchType":"messageId","input":"<the id>","sessionId":"…"}` —
   compare the bytes, they're identical.
5. Try downloading as `erin` (not in that conversation) → 400.
6. Try deleting it as `bob` → "You can only delete your own attachments."
7. Delete as `alice` → 204, row and file both gone.
