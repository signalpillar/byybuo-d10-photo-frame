package local.photoframe;

import android.content.Context;
import android.graphics.Bitmap;
import android.net.Uri;
import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.security.MessageDigest;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import org.json.JSONArray;
import org.json.JSONObject;

/** A small HTTP server for the upload page. It runs only during a session. */
final class Server {
    private static final int MAX_UPLOAD = 20 * 1024 * 1024;
    private static final int MAX_HEADER = 16 * 1024;
    private static final int MAX_WRONG_PINS = 10;

    private final Context context;
    private final String pin;
    private final String token = Session.random("abcdefghijklmnopqrstuvwxyz0123456789", 32);
    private final AtomicInteger wrongPins = new AtomicInteger();
    private final ExecutorService workers = Executors.newFixedThreadPool(6);
    private ServerSocket socket;

    Server(Context context, String pin) {
        this.context = context;
        this.pin = pin;
    }

    void start() throws IOException {
        socket = new ServerSocket();
        socket.setReuseAddress(true);
        socket.bind(new InetSocketAddress(Session.PORT));
        final ServerSocket listening = socket;
        Thread thread = new Thread(new Runnable() {
            @Override public void run() {
                while (!listening.isClosed()) {
                    try {
                        final Socket client = listening.accept();
                        workers.execute(new Runnable() {
                            @Override public void run() { serve(client); }
                        });
                    } catch (Exception e) {
                        if (!listening.isClosed()) android.util.Log.w("PhotoFrame", "accept", e);
                    }
                }
            }
        });
        thread.setDaemon(true);
        thread.start();
    }

    void stop() {
        try { if (socket != null) socket.close(); } catch (IOException ignored) { }
        workers.shutdownNow();
    }

    /** Accept only the frame's own network, and the frame itself for the USB test. */
    private static boolean allowed(InetAddress address) {
        String host = address.getHostAddress().replace("::ffff:", "");
        return address.isLoopbackAddress() || host.startsWith("192.168.43.");
    }

    private static final class Request {
        String method = "";
        Uri uri = Uri.EMPTY;
        final Map<String, String> headers = new HashMap<>();
        String header(String name) { String value = headers.get(name); return value == null ? "" : value; }
    }

    private void serve(Socket client) {
        try (Socket s = client) {
            if (!allowed(s.getInetAddress())) return;
            s.setSoTimeout(20000);
            InputStream in = new BufferedInputStream(s.getInputStream());
            OutputStream out = s.getOutputStream();
            Request request = read(in);
            if (request == null) { text(out, 400, "Bad request"); return; }
            try {
                route(request, in, out);
            } catch (IOException e) {
                throw e;
            } catch (Exception e) {
                android.util.Log.e("PhotoFrame", "request", e);
                text(out, 500, "The frame has an error");
            }
            drain(s, in);
        } catch (IOException e) {
            android.util.Log.w("PhotoFrame", "connection: " + e.getMessage());
        }
    }

    /** Read the rest of a refused upload. If not, the connection resets and the answer is lost. */
    private static void drain(Socket s, InputStream in) throws IOException {
        s.shutdownOutput();
        s.setSoTimeout(3000);
        byte[] buffer = new byte[65536];
        long left = 2L * MAX_UPLOAD;
        try {
            for (int count; left > 0 && (count = in.read(buffer)) > 0; ) left -= count;
        } catch (java.net.SocketTimeoutException ignored) {
            // The client has the answer, and keeps the connection open.
        }
    }

    private static Request read(InputStream in) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        int end = 0;
        while (end < 4) {
            int b = in.read();
            if (b < 0 || bytes.size() > MAX_HEADER) return null;
            bytes.write(b);
            end = (b == (end % 2 == 0 ? '\r' : '\n')) ? end + 1 : (b == '\r' ? 1 : 0);
        }
        String[] lines = bytes.toString("UTF-8").split("\r\n");
        String[] first = lines[0].split(" ");
        if (first.length != 3 || !first[1].startsWith("/")) return null;
        Request request = new Request();
        request.method = first[0];
        request.uri = Uri.parse("http://frame" + first[1]);
        for (int i = 1; i < lines.length; i++) {
            int colon = lines[i].indexOf(':');
            if (colon > 0) {
                request.headers.put(lines[i].substring(0, colon).trim().toLowerCase(Locale.ROOT),
                        lines[i].substring(colon + 1).trim());
            }
        }
        return request;
    }

    private static boolean same(String a, String b) {
        return MessageDigest.isEqual(a.getBytes(), b.getBytes());
    }

    private boolean signedIn(Request request) {
        for (String cookie : request.header("cookie").split(";")) {
            String[] pair = cookie.trim().split("=", 2);
            if (pair.length == 2 && pair[0].equals("frame") && same(pair[1], token)) return true;
        }
        return false;
    }

    private void route(Request request, InputStream in, OutputStream out) throws Exception {
        String path = request.uri.getPath();
        String name = request.uri.getQueryParameter("name");
        if (request.method.equals("GET") && path.equals("/")) {
            String given = request.uri.getQueryParameter("pin");
            if (given != null) {
                if (wrongPins.get() < MAX_WRONG_PINS && same(given, pin)) {
                    send(out, 303, "text/plain", new byte[0],
                            "Location: /\r\nSet-Cookie: frame=" + token + "; HttpOnly; SameSite=Strict; Path=/\r\n");
                    return;
                }
                if (wrongPins.incrementAndGet() >= MAX_WRONG_PINS) endSession();
            }
            send(out, 200, "text/html; charset=utf-8", asset(signedIn(request) ? "index.html" : "pin.html"), "");
            return;
        }
        if (!signedIn(request)) { text(out, 403, "Enter the PIN again"); return; }
        if (request.method.equals("GET") && path.equals("/photos")) {
            JSONObject json = new JSONObject();
            json.put("photos", new JSONArray(Photos.names()));
            json.put("freeMb", Photos.folder().getUsableSpace() / 1000000);
            send(out, 200, "application/json", json.toString().getBytes("UTF-8"), "");
        } else if (request.method.equals("GET") && path.equals("/thumb")) {
            File file = Photos.find(name);
            Bitmap bitmap = file == null ? null : Photos.load(file, 240, 240);
            if (bitmap == null) { text(out, 404, "Not found"); return; }
            ByteArrayOutputStream jpeg = new ByteArrayOutputStream();
            Photos.fit(bitmap, 240, 240).compress(Bitmap.CompressFormat.JPEG, 80, jpeg);
            send(out, 200, "image/jpeg", jpeg.toByteArray(), "");
        } else if (request.method.equals("POST") && request.header("x-frame").equals("1")) {
            // A page from another site cannot send this header.
            if (path.equals("/photo")) upload(request, name == null ? "" : name, in, out);
            else if (path.equals("/delete")) {
                File file = Photos.find(name);
                boolean deleted = file != null && file.delete();
                text(out, deleted ? 200 : 404, deleted ? "Deleted" : "Not found");
            } else text(out, 404, "Not found");
        } else {
            text(out, 404, "Not found");
        }
    }

    private void upload(Request request, String name, InputStream in, OutputStream out) throws Exception {
        long length;
        try { length = Long.parseLong(request.header("content-length")); } catch (NumberFormatException e) { length = -1; }
        if (length <= 0) { text(out, 411, "The photo has no size"); return; }
        if (length > MAX_UPLOAD) { text(out, 413, "The photo is larger than 20 MB"); return; }
        if (Photos.folder().getUsableSpace() < 200_000_000L) { text(out, 507, "The frame is full"); return; }
        File temporary = File.createTempFile("upload", ".tmp", context.getCacheDir());
        try {
            try (FileOutputStream file = new FileOutputStream(temporary)) {
                byte[] buffer = new byte[65536];
                long left = length;
                while (left > 0) {
                    int count = in.read(buffer, 0, (int) Math.min(buffer.length, left));
                    if (count < 0) throw new IOException("The upload stopped");
                    file.write(buffer, 0, count);
                    left -= count;
                }
            }
            String saved;
            // One photo at a time, because the frame has only 1 GB of memory.
            synchronized (Server.class) { saved = Photos.save(temporary, name); }
            if (saved == null) text(out, 415, "The frame cannot read this file");
            else send(out, 201, "application/json", new JSONObject().put("name", saved).toString().getBytes("UTF-8"), "");
        } finally {
            temporary.delete();
        }
    }

    private void endSession() {
        new Thread(new Runnable() {
            @Override public void run() { Session.stop(context, "too many wrong PINs"); }
        }).start();
    }

    private byte[] asset(String name) throws IOException {
        try (InputStream in = context.getAssets().open(name)) {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            for (int count; (count = in.read(buffer)) > 0; ) bytes.write(buffer, 0, count);
            return bytes.toByteArray();
        }
    }

    private static void text(OutputStream out, int code, String message) throws IOException {
        send(out, code, "text/plain; charset=utf-8", message.getBytes("UTF-8"), "");
    }

    private static void send(OutputStream out, int code, String type, byte[] body, String extra) throws IOException {
        String head = "HTTP/1.1 " + code + " Frame\r\nContent-Type: " + type + "\r\nContent-Length: " + body.length
                + "\r\nConnection: close\r\nCache-Control: no-store\r\nX-Content-Type-Options: nosniff\r\n"
                + "Referrer-Policy: no-referrer\r\nContent-Security-Policy: default-src 'self' 'unsafe-inline'; "
                + "img-src 'self' blob:; frame-ancestors 'none'\r\n" + extra + "\r\n";
        out.write(head.getBytes("UTF-8"));
        out.write(body);
        out.flush();
    }
}
