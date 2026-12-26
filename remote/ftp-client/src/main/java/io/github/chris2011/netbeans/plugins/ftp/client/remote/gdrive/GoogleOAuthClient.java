package io.github.chris2011.netbeans.plugins.ftp.client.remote.gdrive;

import io.github.chris2011.netbeans.plugins.ftp.client.connection.FtpConnection;
import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * OAuth client (Google Cloud project, type "Desktop app") used for the Google Drive login.
 * A connection may carry its own client; otherwise the built-in one is used. The built-in client is
 * generated at build time from googleClientId / googleClientSecret (see build.gradle) and is never part of
 * the repository.
 */
public final class GoogleOAuthClient {

    private static final Logger LOG = Logger.getLogger(GoogleOAuthClient.class.getName());
    private static final GoogleOAuthClient BUILT_IN = loadBuiltIn();

    private final String clientId;
    private final String clientSecret;

    private GoogleOAuthClient(String clientId, String clientSecret) {
        this.clientId = clientId;
        this.clientSecret = clientSecret;
    }

    public String getClientId() {
        return clientId;
    }

    public String getClientSecret() {
        return clientSecret;
    }

    /** @return true if this build contains a built-in client, so users don't need their own */
    public static boolean hasBuiltIn() {
        return BUILT_IN != null;
    }

    /**
     * @return the connection's own client if complete, else the built-in one, else null
     */
    public static GoogleOAuthClient forConnection(FtpConnection connection) {
        GoogleOAuthClient own = of(connection.getGoogleClientId(), connection.getGoogleClientSecret());
        return own != null ? own : BUILT_IN;
    }

    private static GoogleOAuthClient of(String id, String secret) {
        if (id == null || id.isBlank() || secret == null || secret.isBlank()) {
            return null;
        }
        return new GoogleOAuthClient(id.trim(), secret.trim());
    }

    private static GoogleOAuthClient loadBuiltIn() {
        try (InputStream in = GoogleOAuthClient.class.getResourceAsStream("google-oauth.properties")) {
            if (in == null) {
                return null;
            }
            Properties p = new Properties();
            p.load(in);
            return of(p.getProperty("clientId"), p.getProperty("clientSecret"));
        } catch (IOException e) {
            LOG.log(Level.WARNING, "Built-in Google OAuth client could not be read", e);
            return null;
        }
    }
}
