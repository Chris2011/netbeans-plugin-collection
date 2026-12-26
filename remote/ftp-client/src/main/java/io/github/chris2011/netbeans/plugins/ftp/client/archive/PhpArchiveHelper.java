package io.github.chris2011.netbeans.plugins.ftp.client.archive;

import io.github.chris2011.netbeans.plugins.ftp.client.connection.FtpConnection;
import io.github.chris2011.netbeans.plugins.ftp.client.remote.FtpClient;
import io.github.chris2011.netbeans.plugins.ftp.client.remote.RemoteClient;
import io.github.chris2011.netbeans.plugins.ftp.client.remote.RemoteException;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Packs/unpacks archives on servers without shell access (FTP, WebDAV): uploads a one-shot
 * PHP script with a random name into the configured web directory, calls it over HTTP(S)
 * with a one-time token and removes it again. The script deletes itself as well and refuses
 * to work when it is older than 10 minutes.
 */
final class PhpArchiveHelper {

    private static final Logger LOG = Logger.getLogger(PhpArchiveHelper.class.getName());
    private static final String TEMPLATE = "archive-helper.php";
    private static final String PREFIX = ".nbftp-";
    private static final SecureRandom RANDOM = new SecureRandom();

    private PhpArchiveHelper() {
    }

    /**
     * @return true if the PHP helper can create this format (PHP has no xz support)
     */
    static boolean supports(RemoteArchiver.Format format) {
        return format != RemoteArchiver.Format.TAR_XZ;
    }

    /**
     * @return true if the PHP helper can extract this file
     */
    static boolean canExtract(String fileName) {
        String lower = fileName.toLowerCase(Locale.ROOT);
        return lower.endsWith(".zip") || lower.endsWith(".tar") || lower.endsWith(".tar.gz")
            || lower.endsWith(".tgz") || lower.endsWith(".tar.bz2") || lower.endsWith(".tbz2")
            || lower.endsWith(".tbz") || lower.endsWith(".gz");
    }

    /**
     * Creates {@code archiveName} in {@code directory} from the given entries of that directory.
     *
     * @return message of the server
     */
    static String compress(FtpClient client, String directory, List<String> names, String archiveName,
            RemoteArchiver.Format format) throws IOException {
        Map<String, String> params = new LinkedHashMap<>();
        params.put("action", "compress");
        params.put("archive", archiveName);
        params.put("format", format.name());
        params.put("items", new JSONArray(new ArrayList<>(names)).toString());
        return run(client, directory, params);
    }

    /**
     * Extracts {@code archiveName} into {@code directory} (the directory containing it).
     *
     * @return message of the server
     */
    static String extract(FtpClient client, String directory, String archiveName) throws IOException {
        Map<String, String> params = new LinkedHashMap<>();
        params.put("action", "extract");
        params.put("archive", archiveName);
        return run(client, directory, params);
    }

    private static String run(FtpClient client, String directory, Map<String, String> params) throws IOException {
        FtpConnection connection = client.getConnection();
        String webRoot = normalize(connection.getWebRoot());
        String token = randomHex(32);
        String scriptName = PREFIX + randomHex(12) + ".php";
        String scriptPath = RemoteClient.childPath(webRoot, scriptName);
        String url = stripSlash(connection.getWebUrl().trim()) + "/" + scriptName;

        params.put("token", token);
        params.put("dir", relativePath(webRoot, normalize(directory)));

        byte[] script = loadTemplate().replace("@@TOKEN@@", token).getBytes(StandardCharsets.UTF_8);
        try {
            client.uploadFile(scriptPath, new ByteArrayInputStream(script));
        } catch (IOException e) {
            String reply = e instanceof RemoteException re && !re.getServerMessage().isEmpty()
                ? re.getServerMessage() : e.getMessage();
            throw new RemoteException("Could not upload the PHP helper to " + scriptPath, reply, e);
        }
        try {
            return post(url, params);
        } finally {
            try {
                client.deleteFile(scriptPath);
            } catch (IOException e) {
                // usually already deleted by the script itself
                LOG.log(Level.FINE, "Helper already removed: {0}", e.getMessage());
            }
        }
    }

    private static String post(String url, Map<String, String> params) throws IOException {
        StringBuilder body = new StringBuilder();
        for (Map.Entry<String, String> e : params.entrySet()) {
            if (body.length() > 0) {
                body.append('&');
            }
            body.append(URLEncoder.encode(e.getKey(), StandardCharsets.UTF_8)).append('=')
                .append(URLEncoder.encode(e.getValue(), StandardCharsets.UTF_8));
        }
        HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(15))
            // POST must survive http -> https redirects, so they are followed manually
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();
        String target = url;
        try {
            for (int hop = 0; hop < 5; hop++) {
                HttpRequest request = HttpRequest.newBuilder(URI.create(target))
                    .timeout(Duration.ofMinutes(30))
                    .header("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
                    .POST(HttpRequest.BodyPublishers.ofString(body.toString()))
                    .build();
                HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
                int status = response.statusCode();
                if (status >= 300 && status < 400 && response.headers().firstValue("Location").isPresent()) {
                    target = URI.create(target).resolve(response.headers().firstValue("Location").get()).toString();
                    continue;
                }
                return interpret(target, status, response.body());
            }
            throw new RemoteException("PHP helper: too many redirects", url);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Cancelled", e);
        } catch (IllegalArgumentException e) {
            throw new RemoteException("PHP helper: invalid web address", url, e);
        }
    }

    private static String interpret(String url, int status, String body) throws RemoteException {
        String text = body == null ? "" : body.trim();
        if (status == 404) {
            throw new RemoteException("PHP helper not found at " + url + " (HTTP 404)",
                "The web address and the server folder in the connection settings do not match.");
        }
        if (text.startsWith("<?php")) {
            throw new RemoteException("PHP is not executed at " + url,
                "The server returns the script as text. Is PHP enabled for this domain?");
        }
        try {
            JSONObject json = new JSONObject(text);
            String message = json.optString("message", "");
            if (json.optBoolean("ok", false)) {
                return message;
            }
            throw new RemoteException("The PHP helper reported an error (HTTP " + status + ")", message);
        } catch (JSONException e) {
            String excerpt = text.length() > 400 ? text.substring(0, 400) + " …" : text;
            throw new RemoteException("Unexpected response from the PHP helper (HTTP " + status + ")", excerpt);
        }
    }

    private static String loadTemplate() throws IOException {
        try (InputStream in = PhpArchiveHelper.class.getResourceAsStream(TEMPLATE)) {
            if (in == null) {
                throw new IOException("Missing resource: " + TEMPLATE);
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    /**
     * Path of {@code target} relative to {@code from}, e.g. ("/www", "/www/a/b") -> "a/b",
     * ("/www/site", "/data") -> "../../data", equal paths -> ".".
     */
    static String relativePath(String from, String target) {
        String[] a = segments(from);
        String[] b = segments(target);
        int common = 0;
        while (common < a.length && common < b.length && a[common].equals(b[common])) {
            common++;
        }
        StringBuilder sb = new StringBuilder();
        for (int i = common; i < a.length; i++) {
            sb.append(sb.length() > 0 ? "/" : "").append("..");
        }
        for (int i = common; i < b.length; i++) {
            sb.append(sb.length() > 0 ? "/" : "").append(b[i]);
        }
        return sb.length() == 0 ? "." : sb.toString();
    }

    private static String[] segments(String path) {
        String p = normalize(path);
        return p.equals("/") ? new String[0] : p.substring(1).split("/");
    }

    private static String normalize(String path) {
        if (path == null || path.isBlank()) {
            return "/";
        }
        String p = path.trim().replace('\\', '/').replaceAll("/{2,}", "/");
        if (!p.startsWith("/")) {
            p = "/" + p;
        }
        return p.length() > 1 && p.endsWith("/") ? p.substring(0, p.length() - 1) : p;
    }

    private static String stripSlash(String url) {
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }

    private static String randomHex(int bytes) {
        byte[] b = new byte[bytes];
        RANDOM.nextBytes(b);
        return HexFormat.of().formatHex(b);
    }
}
