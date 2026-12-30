package io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.filetypes.cs.lsp;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.openide.util.RequestProcessor;

/**
 * Sits between NetBeans and csharp-ls. It answers what the client of NetBeans does not know (it would log an
 * UnsupportedOperationException for {@code client/registerCapability}) and asks for the errors of all files: csharp-ls
 * only tells them on request, which NetBeans never makes.
 */
final class ServerConnection {

    private static final Logger LOG = Logger.getLogger(ServerConnection.class.getName());
    private static final RequestProcessor RP = new RequestProcessor(ServerConnection.class);
    private static final String WORKSPACE = "netbeans-workspace-diagnostics";
    private static final String DOCUMENT = "netbeans-diagnostics:";
    private static final String END_OF_HEADER = "\r\n\r\n";
    private static final int DELAY = 700;

    private final InputStream server;
    private final OutputStream target;
    private final RequestProcessor.Task askForAll = RP.create(this::askForAll);
    private final RequestProcessor.Task askForOpened = RP.create(this::askForOpened);
    private final Set<String> opened = ConcurrentHashMap.newKeySet();
    /** Questions without an answer yet, and whether something changed since. */
    private final Map<String, Boolean> pending = new HashMap<>();
    private int asked;

    ServerConnection(InputStream server, OutputStream target) {
        this.server = server;
        this.target = target;
    }

    /** The messages of the server for NetBeans. */
    InputStream input() {
        return new InputStream() {
            private InputStream message = InputStream.nullInputStream();

            @Override
            public int read() throws IOException {
                byte[] one = new byte[1];
                return read(one, 0, 1) < 0 ? -1 : one[0] & 0xff;
            }

            @Override
            public int read(byte[] bytes, int offset, int length) throws IOException {
                if (length == 0) {
                    return 0;
                }
                while (message.available() == 0) {
                    byte[] body = next();
                    if (body == null) {
                        CSharpDiagnostics.getInstance().updateAll(ServerConnection.this, Map.of());
                        return -1;
                    }
                    String text = forNetBeans(new String(body, StandardCharsets.UTF_8));
                    if (text != null) {
                        message = new ByteArrayInputStream(frame(text.getBytes(StandardCharsets.UTF_8)));
                    }
                }
                return message.read(bytes, offset, length);
            }

            @Override
            public void close() throws IOException {
                server.close();
            }
        };
    }

    /** The messages of NetBeans for the server. NetBeans flushes after each one. */
    OutputStream output() {
        return new OutputStream() {
            private final ByteArrayOutputStream message = new ByteArrayOutputStream();

            @Override
            public synchronized void write(int value) {
                message.write(value);
            }

            @Override
            public synchronized void write(byte[] bytes, int offset, int length) {
                message.write(bytes, offset, length);
            }

            @Override
            public synchronized void flush() throws IOException {
                byte[] bytes = message.toByteArray();
                message.reset();
                send(bytes);
                sent(new String(bytes, StandardCharsets.UTF_8));
            }

            @Override
            public void close() throws IOException {
                target.close();
            }
        };
    }

    private byte[] next() throws IOException {
        int length = -1;
        for (String line = line(); line != null; line = line()) {
            if (line.isEmpty()) {
                byte[] body = server.readNBytes(length);
                if (body.length < length) {
                    throw new EOFException();
                }
                return body;
            }
            if (line.regionMatches(true, 0, "Content-Length:", 0, 15)) {
                length = Integer.parseInt(line.substring(15).trim());
            }
        }
        return null;
    }

    private String line() throws IOException {
        StringBuilder line = new StringBuilder();
        for (int c = server.read(); c >= 0; c = server.read()) {
            if (c == '\n') {
                return line.toString();
            }
            if (c != '\r') {
                line.append((char) c);
            }
        }
        return null;
    }

    private static byte[] frame(byte[] body) {
        byte[] header = ("Content-Length: " + body.length + END_OF_HEADER).getBytes(StandardCharsets.US_ASCII);
        byte[] frame = Arrays.copyOf(header, header.length + body.length);
        System.arraycopy(body, 0, frame, header.length, body.length);
        return frame;
    }

    private void send(byte[] frame) throws IOException {
        synchronized (target) {
            target.write(frame);
            target.flush();
        }
    }

    private void send(JSONObject message) {
        try {
            send(frame(message.put("jsonrpc", "2.0").toString().getBytes(StandardCharsets.UTF_8)));
        } catch (IOException ex) {
            LOG.log(Level.FINE, "the server is gone", ex);
        }
    }

    /** While the server loads it answers nothing, and two open questions with one id end it: so one at a time. */
    void ask(String question, String method, JSONObject parameters) {
        String id;
        synchronized (pending) {
            if (pending.computeIfPresent(question, (q, again) -> true) != null) {
                return;
            }
            pending.put(question, false);
            id = question + '#' + ++asked;
        }
        send(new JSONObject().put("id", id).put("method", method).put("params", parameters));
    }

    /** @return the question */
    private String answered(JSONObject message) {
        String question = message.getString("id").replaceFirst("#\\d+$", "");
        synchronized (pending) {
            if (Boolean.TRUE.equals(pending.remove(question))) {
                (question.equals(WORKSPACE) ? askForAll : askForOpened).schedule(0);
            }
        }
        return question;
    }

    private void askForAll() {
        ask(WORKSPACE, "workspace/diagnostic", new JSONObject().put("previousResultIds", new JSONArray()));
        askForOpened();
    }

    private void askForOpened() {
        for (String uri : opened) {
            ask(DOCUMENT + uri, "textDocument/diagnostic", new JSONObject().put("textDocument", new JSONObject().put("uri", uri)));
        }
    }

    /** While typing only the files in the editor are worth the time. */
    private void sent(String message) {
        boolean open = message.contains("\"textDocument/didOpen\"");
        if (open || message.contains("\"textDocument/didClose\"")) {
            String uri = new JSONObject(message.substring(message.indexOf(END_OF_HEADER) + END_OF_HEADER.length()))
                    .getJSONObject("params").getJSONObject("textDocument").getString("uri");
            if (open) {
                opened.add(uri);
                askForOpened.schedule(DELAY);
            } else {
                opened.remove(uri);
            }
        } else if (message.contains("\"textDocument/didChange\"")) {
            askForOpened.schedule(DELAY);
        } else if (message.contains("\"textDocument/didSave\"")) {
            askForAll.schedule(DELAY);
        }
    }

    /** @return null when the message is not for NetBeans */
    private String forNetBeans(String text) {
        try {
            if (text.contains("\"client/registerCapability\"") || text.contains("\"client/unregisterCapability\"")) {
                JSONObject message = new JSONObject(text);
                if (message.optString("method").endsWith("registerCapability")) {
                    send(new JSONObject().put("id", message.get("id")).put("result", JSONObject.NULL));
                    return null;
                }
            } else if (text.contains("\"window/logMessage\"") && text.contains("Finished loading")) {
                askForAll.schedule(0);
            } else if (text.contains("\"" + WORKSPACE + "\"")) {
                JSONObject message = new JSONObject(text);
                answered(message);
                found(message.optJSONObject("result"));
                return null;
            } else if (text.contains("\"" + DOCUMENT)) {
                JSONObject message = new JSONObject(text);
                String uri = answered(message).substring(DOCUMENT.length());
                JSONObject result = message.optJSONObject("result");
                if (result == null || !result.has("items")) {
                    return null;
                }
                CSharpDiagnostics.getInstance().updateFile(this, uri, Diagnostic.parse(result.getJSONArray("items")));
                return new JSONObject().put("jsonrpc", "2.0").put("method", "textDocument/publishDiagnostics").put("params",
                        new JSONObject().put("uri", uri).put("diagnostics", result.getJSONArray("items"))).toString();
            }
        } catch (JSONException ex) {
            LOG.log(Level.INFO, "unexpected message of csharp-ls", ex);
        }
        return text;
    }

    private void found(JSONObject result) {
        if (result == null) {
            return; // an old server or an error
        }
        Map<String, List<Diagnostic>> files = new HashMap<>();
        for (Object item : result.getJSONArray("items")) {
            JSONObject file = (JSONObject) item;
            String uri = file.getString("uri");
            if (file.has("items") && !uri.contains("/obj/")) { // nobody corrects generated files
                files.computeIfAbsent(uri, u -> new ArrayList<>()).addAll(Diagnostic.parse(file.getJSONArray("items")));
            }
        }
        CSharpDiagnostics.getInstance().updateAll(this, files);
    }
}
