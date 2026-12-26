package io.github.chris2011.netbeans.plugins.ftp.client.connection;

import io.github.chris2011.netbeans.plugins.ftp.client.shared.FtpIcons;

import java.beans.PropertyChangeListener;
import java.beans.PropertyChangeSupport;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Collections;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.json.JSONTokener;
import org.openide.awt.NotificationDisplayer;

public class FtpConnectionManager {

    public static final String PROP_CONNECTIONS_CHANGED = "connectionsChanged";
    public static final String PROP_CONNECTION_STATE_CHANGED = "connectionStateChanged";

    private static FtpConnectionManager instance;
    private static final Logger LOGGER = Logger.getLogger(FtpConnectionManager.class.getName());

    private final List<FtpConnection> connections;
    private final PropertyChangeSupport pcs;
    private final Path configFile;

    private FtpConnectionManager() {
        this.connections = new java.util.concurrent.CopyOnWriteArrayList<>();
        this.pcs = new PropertyChangeSupport(this);

        // Create config directory in user home/.netbeans/ftp-client/
        String userHome = System.getProperty("user.home");
        Path configDir = Paths.get(userHome, ".netbeans", "ftp-client");
        this.configFile = configDir.resolve("connections.json");
        LOGGER.log(Level.FINE, "Using configuration file at {0}", configFile);

        try {
            Files.createDirectories(configDir);
        } catch (IOException e) {
            LOGGER.log(Level.WARNING, "Failed to create config directory: {0}", e.getMessage());
        }

        loadConnections();
        LOGGER.log(Level.INFO, "FtpConnectionManager initialised with {0} connection(s)", connections.size());
    }

    public static synchronized FtpConnectionManager getInstance() {
        if (instance == null) {
            instance = new FtpConnectionManager();
        }
        return instance;
    }

    public void addConnection(FtpConnection connection) {
        connection.setConnected(false);
        connections.add(connection);
        saveConnections();
        pcs.firePropertyChange(PROP_CONNECTIONS_CHANGED, null, connection);
    }

    public void removeConnection(FtpConnection connection) {
        connection.setConnected(false);

        if (connections.remove(connection)) {
            saveConnections();
            pcs.firePropertyChange(PROP_CONNECTIONS_CHANGED, connection, null);
        }
    }

    public void updateConnection(FtpConnection connection, String previousName) {
        int index = connections.indexOf(connection);
        if (index >= 0) {
            connections.set(index, connection);
            saveConnections();
            // old value must differ from new value, otherwise PropertyChangeSupport drops the event
            pcs.firePropertyChange(PROP_CONNECTIONS_CHANGED, null, connection);
        }
    }

    public List<FtpConnection> getConnections() {
        return Collections.unmodifiableList(connections);
    }

    public void fireConnectionsChanged() {
        pcs.firePropertyChange(PROP_CONNECTIONS_CHANGED, null, connections);
    }

    public void fireConnectionStateChanged(FtpConnection connection) {
        pcs.firePropertyChange(PROP_CONNECTION_STATE_CHANGED, null, connection);
    }

    public void addPropertyChangeListener(PropertyChangeListener listener) {
        pcs.addPropertyChangeListener(listener);
    }

    public void removePropertyChangeListener(PropertyChangeListener listener) {
        pcs.removePropertyChangeListener(listener);
    }

    private void loadConnections() {
        LOGGER.log(Level.FINE, "Checking for connection config at {0}", configFile);
        if (!Files.exists(configFile)) {
            LOGGER.fine("No FTP connection configuration file present yet");
            return; // No config file yet
        }

        try (BufferedReader reader = Files.newBufferedReader(configFile)) {
            StringBuilder json = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                json.append(line);
            }

            LOGGER.log(Level.FINER, "Read FTP connection JSON: {0}", json);

            if (json.length() > 0) {
                parseConnections(json.toString());
                // Fire property change to notify UI about loaded connections
                LOGGER.log(Level.INFO, "Loaded {0} FTP connection(s) from disk", connections.size());
                pcs.firePropertyChange(PROP_CONNECTIONS_CHANGED, null, connections);
            }
        } catch (IOException e) {
            LOGGER.log(Level.SEVERE, "Failed to load connections", e);
        }
    }

    private void saveConnections() {
        try {
            String json = connectionsToJson();
            Path tmp = configFile.resolveSibling(configFile.getFileName() + ".tmp");
            Files.writeString(tmp, json, StandardCharsets.UTF_8);
            Files.move(tmp, configFile, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            String errorMessage = "Failed to save connections: " + e.getMessage();
            LOGGER.log(Level.SEVERE, errorMessage, e);

            NotificationDisplayer.getDefault().notify(
                "Connection Save Error",
                FtpIcons.getNotificationIcon(),
                "Failed to save FTP connections to file",
                new javax.swing.AbstractAction("Details") {
                @Override
                public void actionPerformed(java.awt.event.ActionEvent e) {
                    javax.swing.JOptionPane.showMessageDialog(
                        null,
                        errorMessage,
                        "Connection Save Error Details",
                        javax.swing.JOptionPane.ERROR_MESSAGE
                    );
                }
            },
                NotificationDisplayer.Priority.HIGH
            );
        }
    }

    private String connectionsToJson() {
        JSONArray array = new JSONArray();
        for (FtpConnection conn : connections) {
            String password = conn.getPassword();
            String passwordHash = conn.getPasswordHash();
            String salt = conn.getSalt();

            if (!conn.isSavePassword()) {
                passwordHash = null;
                salt = null;
                conn.setPasswordHash(null);
                conn.setSalt(null);
            } else if (password != null && !password.isEmpty()) {
                salt = generateSalt();
                passwordHash = hashPassword(password, salt);
                conn.setSalt(salt);
                conn.setPasswordHash(passwordHash);
                LOGGER.log(Level.FINE, "Generated new password hash for connection {0}", conn.getId());
            }

            JSONObject obj = new JSONObject();
            obj.put("id", conn.getId());
            obj.put("name", conn.getName() == null ? "" : conn.getName());
            obj.put("host", conn.getHost() == null ? "" : conn.getHost());
            obj.put("port", conn.getPort());
            obj.put("username", conn.getUsername() == null ? "" : conn.getUsername());
            obj.put("passwordHash", passwordHash == null ? "" : passwordHash);
            obj.put("salt", salt == null ? "" : salt);
            obj.put("savePassword", conn.isSavePassword());
            obj.put("passiveMode", conn.isPassiveMode());
            obj.put("protocol", conn.getProtocol().name());
            obj.put("webUrl", conn.getWebUrl() == null ? "" : conn.getWebUrl());
            obj.put("webRoot", conn.getWebRoot() == null ? "" : conn.getWebRoot());
            obj.put("googleClientId", conn.getGoogleClientId() == null ? "" : conn.getGoogleClientId());
            obj.put("googleClientSecret", conn.getGoogleClientSecret() == null ? "" : conn.getGoogleClientSecret());
            array.put(obj);
        }
        return array.toString(2);
    }

    private void parseConnections(String jsonContent) {
        try {
            Object parsed = new JSONTokener(new StringReader(jsonContent)).nextValue();
            JSONArray connectionArray = extractConnectionArray(parsed);
            if (connectionArray == null) {
                LOGGER.log(Level.WARNING, "FTP connection config did not contain an array of connections: {0}", parsed);
                return;
            }

            connections.clear();

            for (int i = 0; i < connectionArray.length(); i++) {
                Object value = connectionArray.opt(i);
                if (!(value instanceof JSONObject connectionObject)) {
                    LOGGER.log(Level.WARNING, "Skipping non-object value at index {0}: {1}", new Object[]{i, value});
                    continue;
                }

                String id = trimToNull(optString(connectionObject, "id"));
                String name = trimToNull(optString(connectionObject, "name"));
                String host = trimToNull(optString(connectionObject, "host"));
                String username = trimToNull(optString(connectionObject, "username"));

                String protocolName = trimToNull(optString(connectionObject, "protocol"));
                Protocol protocol = Protocol.FTP; // default
                if (protocolName != null) {
                    try {
                        protocol = Protocol.valueOf(protocolName);
                    } catch (IllegalArgumentException e) {
                        LOGGER.log(Level.WARNING, "Unknown protocol: {0}, using FTP", protocolName);
                    }
                }

                // OAuth based services (Google Drive) have neither host nor username
                if (!protocol.requiresOAuth() && isBlank(host)) {
                    LOGGER.log(Level.WARNING, "Skipping connection with missing host: {0}", connectionObject);
                    continue;
                }

                int port = connectionObject.has("port")
                    ? connectionObject.optInt("port", 21)
                    : 21;
                boolean passiveMode = connectionObject.has("passiveMode")
                    ? connectionObject.optBoolean("passiveMode", true)
                    : true;
                String passwordHash = trimToNull(optString(connectionObject, "passwordHash"));
                String salt = trimToNull(optString(connectionObject, "salt"));
                boolean savePassword = connectionObject.optBoolean("savePassword", true);

                FtpConnection connection = new FtpConnection(id, name, host != null ? host : "", port,
                    username != null ? username : "", "");
                connection.setSavePassword(savePassword);
                connection.setWebUrl(trimToNull(optString(connectionObject, "webUrl")));
                connection.setWebRoot(trimToNull(optString(connectionObject, "webRoot")));
                connection.setGoogleClientId(trimToNull(optString(connectionObject, "googleClientId")));
                connection.setGoogleClientSecret(trimToNull(optString(connectionObject, "googleClientSecret")));
                connection.setPassiveMode(passiveMode);
                connection.setProtocol(protocol);
                connection.setConnected(false);
                connection.setPasswordHash(passwordHash);
                connection.setSalt(salt);

                connections.add(connection);
                LOGGER.log(
                    Level.INFO,
                    "Loaded FTP connection {0} (id={1}, host={2}, port={3}, passive={4}, hasPasswordHash={5})",
                    new Object[]{
                        name != null ? name : username,
                        connection.getId(),
                        host,
                        port,
                        passiveMode,
                        passwordHash != null && salt != null
                    }
                );
            }
        } catch (JSONException ex) {
            LOGGER.log(Level.SEVERE, "Failed to parse FTP connection JSON", ex);
        }
    }

    private JSONArray extractConnectionArray(Object parsed) {
        if (parsed instanceof JSONArray array) {
            return array;
        }
        if (parsed instanceof JSONObject obj) {
            if (obj.has("connections")) {
                Object connectionsValue = obj.opt("connections");
                if (connectionsValue instanceof JSONArray) {
                    return (JSONArray) connectionsValue;
                }
                LOGGER.log(Level.WARNING, "Expected 'connections' to be an array but was: {0}", connectionsValue);
            }
        }
        return null;
    }

    private String optString(JSONObject object, String key) {
        if (!object.has(key)) {
            return null;
        }
        Object value = object.opt(key);
        if (value == null || value == JSONObject.NULL) {
            return null;
        }
        return value.toString();
    }

    private boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private String generateSalt() {
        SecureRandom random = new SecureRandom();
        byte[] salt = new byte[16];
        random.nextBytes(salt);
        return Base64.getEncoder().encodeToString(salt);
    }

    private String hashPassword(String password, String salt) {
        return hashPassword(password, salt, StandardCharsets.UTF_8);
    }

    private String hashPassword(String password, String salt, java.nio.charset.Charset charset) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            md.update(Base64.getDecoder().decode(salt));
            byte[] hashedPassword = md.digest(password.getBytes(charset));
            return Base64.getEncoder().encodeToString(hashedPassword);
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("SHA-256 not available", e);
        }
    }

    public boolean verifyPassword(FtpConnection connection, String enteredPassword) {
        String expectedHash = connection.getPasswordHash();
        String salt = connection.getSalt();

        if (expectedHash == null || salt == null) {
            return false;
        }

        try {
            if (MessageDigest.isEqual(expectedHash.getBytes(StandardCharsets.US_ASCII),
                    hashPassword(enteredPassword, salt).getBytes(StandardCharsets.US_ASCII))) {
                return true;
            }
            // Hashes written by older versions used the platform charset
            return MessageDigest.isEqual(expectedHash.getBytes(StandardCharsets.US_ASCII),
                hashPassword(enteredPassword, salt, java.nio.charset.Charset.defaultCharset())
                    .getBytes(StandardCharsets.US_ASCII));
        } catch (IllegalArgumentException e) {
            LOGGER.log(Level.WARNING, "Invalid stored salt for connection {0}", connection.getId());
            return false;
        }
    }
}
