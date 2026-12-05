# Attachments

Section 7, owned by Douglass (@Doomsdaysfall). Sending files in conversations,
downloading them again, and deleting them. Swagger tag: **Attachments**,
under `/api/attachments`.

## How it works

Uploads are multipart POSTs to `/api/attachments/fileupload/{conversationId}`.
The flow has two writes and the order matters:

1. A message row is created with the body `[attachment] filename`, so the
   file shows up in the chat history like any other message.
2. The file bytes are written to `data/uploads/` under a UUID name, and
   a row goes into the attachments table linking them.

If step 2 fails, step 1 is rolled back. You never get a chat message
pointing at a file that doesn't exist, and you never get a file on disk
with no row pointing at it. That cleanup is the part most student
projects get wrong, so it's worth mentioning.

## Rules

- Allowed extensions: txt, png, jpeg, jpg, rar, zip, pdf, gif, docx.
  Anything else is rejected before we touch the disk.
- Max size 15 MB.
- Files are stored under random UUID names, so a file called
  `../../xampp/mysql/data` can't overwrite anything. The original name
  is only kept in the database for display.
- You have to be a member of the conversation to upload, download or
  delete.
- Only the person who uploaded a file can delete it. Deleting removes
  the database row always and the file on disk best-effort, so a missing
  file never blocks the delete.
- Attachment messages are immutable: you can't edit or delete them from
  the chat side. Editing would orphan the file reference, and deleting
  the message would strand the file on disk, so both are rejected. The
  way to remove an attachment is the attachment delete endpoint.

## Endpoints

- `POST /fileupload/{conversationId}` — multipart, fields `sessionId`
  and `file`. Returns 201 with the attachment id.
- `POST /filedownload/{conversationId}` — body `{"sessionId","searchType","input"}`.
  You can look a file up by id, name, type or uploader. Returns the raw
  bytes with the original filename in the content-disposition header.
  If the stored mime type is missing or garbage we fall back to
  octet-stream instead of crashing.
- `DELETE /fileDeletion/{attachmentId}?sessionId=` — owner only, 204 on
  success.

## Tests

`AttachmentServiceTest` — 17 tests. The important ones: when the disk
write fails the message row goes too, when the insert fails the stored
file gets deleted, path traversal in filenames is rejected, downloading
by id/name/uploader all work and all throw on a miss, delete refuses
non-owners, and delete still removes the row when the file is already
gone from disk. Mockito with a temp folder, so no real uploads pile up.

## Trying it

1. Upload a small png to a conversation you're in → 201, and the chat
   history shows `[attachment] name.png` from you.
2. Try a `.exe` → 400 before anything hits the disk.
3. Download it back by name → same bytes, original filename.
4. Have the other member try to delete it → 400. Delete it yourself → 204.
