package io.github.chris2011.netbeans.plugins.nbsshfs.connection;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.openide.util.NbPreferences;

/**
 * Persists SSH connection profiles via NbPreferences (stored in NetBeans userdir).
 * Passwords are stored as SHA-256 hashes — never plain-text.
 */
public final class RemoteConnectionConfig {

    private static final Logger LOG = Logger.getLogger(RemoteConnectionConfig.class.getName());
    private static final String PREF_KEY = "connections_json";
    private static final int MAX_PROFILES = 20;

    private RemoteConnectionConfig() {}

    public static List<ConnectionProfile> load() {
        String json = NbPreferences.forModule(RemoteConnectionConfig.class).get(PREF_KEY, "[]");
        return parseJson(json);
    }

    public static void save(List<ConnectionProfile> profiles) {
        NbPreferences.forModule(RemoteConnectionConfig.class).put(PREF_KEY, toJson(profiles));
    }

    /** Upsert by host+port+username; most-recent-first; capped at MAX_PROFILES. */
    public static void upsert(String host, int port, String username,
                              String plainPassword, String lastPath) {
        List<ConnectionProfile> profiles = load();
        profiles.removeIf(p -> p.host.equals(host) && p.port == port && p.username.equals(username));
        profiles.add(0, new ConnectionProfile(host, port, username, hashPassword(plainPassword), lastPath));
        while (profiles.size() > MAX_PROFILES) profiles.remove(profiles.size() - 1);
        save(profiles);
    }

    public static void updateLastPath(String host, int port, String username, String lastPath) {
        List<ConnectionProfile> profiles = load();
        for (int i = 0; i < profiles.size(); i++) {
            ConnectionProfile p = profiles.get(i);
            if (p.host.equals(host) && p.port == port && p.username.equals(username)) {
                profiles.set(i, new ConnectionProfile(p.host, p.port, p.username, p.passwordHash, lastPath));
                break;
            }
        }
        save(profiles);
    }

    public static String hashPassword(String plainPassword) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256")
                    .digest(plainPassword.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(hash);
        } catch (NoSuchAlgorithmException ex) {
            LOG.log(Level.WARNING, "SHA-256 not available", ex);
            return "";
        }
    }

    // -------------------------------------------------------------------------
    // Minimal JSON — avoids third-party dependency
    // -------------------------------------------------------------------------

    private static String toJson(List<ConnectionProfile> profiles) {
        StringBuilder sb = new StringBuilder("[\n");
        for (int i = 0; i < profiles.size(); i++) {
            ConnectionProfile p = profiles.get(i);
            sb.append("  {\n")
              .append("    \"host\": \"").append(escape(p.host)).append("\",\n")
              .append("    \"port\": ").append(p.port).append(",\n")
              .append("    \"username\": \"").append(escape(p.username)).append("\",\n")
              .append("    \"passwordHash\": \"").append(escape(p.passwordHash)).append("\",\n")
              .append("    \"lastPath\": \"").append(escape(p.lastPath)).append("\"\n")
              .append("  }").append(i < profiles.size() - 1 ? "," : "").append("\n");
        }
        return sb.append("]").toString();
    }

    private static List<ConnectionProfile> parseJson(String json) {
        List<ConnectionProfile> result = new ArrayList<>();
        if (json == null || json.isBlank()) return result;
        try {
            int start = 0;
            while ((start = json.indexOf('{', start)) >= 0) {
                int end = json.indexOf('}', start);
                if (end < 0) break;
                String block = json.substring(start + 1, end);
                start = end + 1;

                String host         = extractString(block, "host");
                String portStr      = extractValue(block,  "port");
                String username     = extractString(block, "username");
                String passwordHash = extractString(block, "passwordHash");
                String lastPath     = extractString(block, "lastPath");

                if (host == null || username == null) continue;
                int port = 22;
                try { port = Integer.parseInt(portStr.trim()); } catch (Exception ignored) {}
                result.add(new ConnectionProfile(host, port, username,
                        passwordHash != null ? passwordHash : "",
                        lastPath     != null ? lastPath     : "/"));
            }
        } catch (Exception ex) {
            LOG.log(Level.WARNING, "Failed to parse connections JSON", ex);
        }
        return result;
    }

    private static String extractString(String block, String key) {
        int q1 = findValueStart(block, key, true);
        if (q1 < 0) return null;
        int q2 = block.indexOf('"', q1 + 1);
        if (q2 < 0) return null;
        return unescape(block.substring(q1 + 1, q2));
    }

    private static String extractValue(String block, String key) {
        int vs = findValueStart(block, key, false);
        if (vs < 0) return "22";
        int ve = vs;
        while (ve < block.length() && ",\n}".indexOf(block.charAt(ve)) < 0) ve++;
        return block.substring(vs, ve).trim();
    }

    /** Finds the start of the value for key. If quoted=true, returns index of opening quote. */
    private static int findValueStart(String block, String key, boolean quoted) {
        String search = "\"" + key + "\"";
        int k = block.indexOf(search);
        if (k < 0) return -1;
        int vs = k + search.length();
        while (vs < block.length() && (block.charAt(vs) == ' ' || block.charAt(vs) == ':')) vs++;
        if (quoted) {
            // vs should now be at the opening quote
            if (vs < block.length() && block.charAt(vs) == '"') return vs;
            return -1;
        }
        return vs;
    }

    private static String escape(String s) {
        return s == null ? "" : s.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private static String unescape(String s) {
        return s == null ? "" : s.replace("\\\"", "\"").replace("\\\\", "\\");
    }
}
