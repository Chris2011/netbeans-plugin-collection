package io.github.chris2011.netbeans.plugins.ftp.client.connection;

public enum Protocol {
    FTP("ftp", 21, "🗂 FTP (Unencrypted connection)"),
    FTPS("ftps", 21, "🔐 FTP-SSL (Explicit AUTH TLS)"),
    SFTP("sftp", 22, "🔒 SFTP (SSH connection)"),
    WEBDAV_HTTP("http", 80, "☁ WebDAV (HTTP)"),
    WEBDAV_HTTPS("https", 443, "🔒 WebDAV (HTTPS)"),
    SMB("smb", 445, "💾 SMB (Server Message Block)"),
    // Cloud services
    GOOGLE_DRIVE("gdrive", 443, "🌐 Google Drive");
    // Not yet implemented:
    // S3("s3", 443, "☁ Amazon S3"),
    // GOOGLE_CLOUD("gs", 443, "☁ Google Cloud Storage"),
    // DROPBOX("dropbox", 443, "📁 Dropbox"),
    // ONEDRIVE("onedrive", 443, "💼 Microsoft OneDrive"),
    // SHAREPOINT("sharepoint", 443, "💼 Microsoft SharePoint"),
    // BOX("box", 443, "📦 Box");

    private final String scheme;
    private final int defaultPort;
    private final String displayName;

    Protocol(String scheme, int defaultPort, String displayName) {
        this.scheme = scheme;
        this.defaultPort = defaultPort;
        this.displayName = displayName;
    }

    public String getScheme() {
        return scheme;
    }

    public int getDefaultPort() {
        return defaultPort;
    }

    public String getDisplayName() {
        return displayName;
    }

    public static Protocol fromDisplayName(String displayName) {
        if (displayName == null) {
            return FTP; // default
        }

        for (Protocol protocol : values()) {
            if (protocol.displayName.equals(displayName)) {
                return protocol;
            }
        }
        return FTP; // default fallback
    }

    public static Protocol fromScheme(String scheme) {
        if (scheme == null) {
            return FTP;
        }

        for (Protocol protocol : values()) {
            if (protocol.scheme.equalsIgnoreCase(scheme)) {
                return protocol;
            }
        }
        return FTP;
    }

    public boolean isImplemented() {
        return this == FTP || this == FTPS || this == SFTP ||
               this == WEBDAV_HTTP || this == WEBDAV_HTTPS || this == SMB ||
               this == GOOGLE_DRIVE;
    }

    public boolean requiresShare() {
        return this == SMB;
    }

    public boolean requiresOAuth() {
        return this == GOOGLE_DRIVE;
    }
}
