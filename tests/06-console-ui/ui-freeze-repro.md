# Reproducing the UI freeze (blocked EDT)

The Swing client makes every HTTP call on the Event Dispatch Thread -
the single thread Swing uses for painting and input. While a call is in
flight the thread is parked inside `HttpClient.send()`, so nothing
repaints and no clicks are processed. On localhost this is invisible
(calls finish in milliseconds). These steps add latency so you can
actually watch it happen.

## Method A - blackhole server (deterministic, ~10 second freeze)

No server changes needed. You point the client at an IP that never
answers, so every request hangs until the client's own 10s timeout.

1. In `client/gui/ApiClient.java` change:

   ```java
   static final String BASE = "http://localhost:8080";
   ```

   to:

   ```java
   static final String BASE = "http://192.0.2.1:8080";
   ```

   (`192.0.2.1` is RFC 5737 TEST-NET-1 - guaranteed unassigned, so the
   TCP connect gets no reply instead of a fast "connection refused".)

2. `mvn compile`, run `com.ptetext.client.gui.ApiClient`.
3. Enter any username/password, click **Log in**.
4. Watch for ~10 seconds:
   - the button stays visually pressed
   - typing in the fields does nothing
   - clicking either button does nothing
   - try dragging the window - it doesn't move, or smears without
     repainting
   - after ~5s Windows marks the title bar **"(Not Responding)"** -
     that's the OS noticing the message pump is starved
5. At the 10s mark the request times out, the thread unblocks, the
   window jumps back to life all at once and "Login failed" appears.

Every queued click you made while it was frozen then fires at once -
input wasn't lost, it was buffered.

## Method B - realistic version (server up, database down)

Closer to what could actually happen during the demo:

1. Start MySQL + the server, open the client, log in (works fine).
2. Stop MySQL in the XAMPP control panel.
3. Click **Refresh** or open a chat.
4. The server stalls waiting on its dead connection pool, the client
   blocks on the EDT, same frozen window as above until the 10s
   client-side timeout.

(Less deterministic than A - sometimes pooled connections fail fast
instead of hanging. Use A when you want the guarantee.)

## Why it freezes

Swing is single-threaded: one thread (the EDT) paints everything and
processes every event. `login()`, `refreshChats()`, `send()` etc. all
call `ApiClient`, which does a blocking `HTTP.send()` right there on
that thread. While it's parked, nothing else can run - no paint, no
input. The fix is moving network calls off the EDT (`SwingWorker` or a
background executor, then `SwingUtilities.invokeLater` for the UI
update). The 3s auto-refresh timer makes it slightly worse because it
also fires on the EDT - a slow server means a hiccup every 3 seconds.

## What good looks like after the fix

Same steps, same blackhole IP: the window stays draggable and responsive
the whole time, the button can show a "working..." state, and the
failure dialog appears when the background call finishes - the UI
itself never stops reacting.
