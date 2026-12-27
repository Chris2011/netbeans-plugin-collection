package io.github.chris2011.netbeans.plugins.nbsshfs.connection;

public final class ConnectionProfile {

    public final String host;
    public final int    port;
    public final String username;
    /** SHA-256 hash of the password, Base64-encoded. Never the plain password. */
    public final String passwordHash;
    /** Last used remote path for this connection. */
    public final String lastPath;

    public ConnectionProfile(String host, int port, String username,
                             String passwordHash, String lastPath) {
        this.host         = host;
        this.port         = port;
        this.username     = username;
        this.passwordHash = passwordHash;
        this.lastPath     = lastPath != null ? lastPath : "/";
    }

    public boolean matchesPassword(String plainPassword) {
        if (plainPassword == null || passwordHash == null) return false;
        return passwordHash.equals(RemoteConnectionConfig.hashPassword(plainPassword));
    }

    @Override
    public String toString() {
        return username + "@" + host + ":" + port;
    }
}
