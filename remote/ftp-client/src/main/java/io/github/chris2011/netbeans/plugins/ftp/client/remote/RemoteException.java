package io.github.chris2011.netbeans.plugins.ftp.client.remote;

import java.io.IOException;

/**
 * I/O failure reported by the remote server. Carries the raw server reply
 * (FTP reply text, SFTP status, HTTP status, SMB NT status, ...) so it can be
 * shown to the user.
 */
public class RemoteException extends IOException {

    private static final long serialVersionUID = 1L;

    private final String serverMessage;

    public RemoteException(String message, String serverMessage) {
        this(message, serverMessage, null);
    }

    public RemoteException(String message, String serverMessage, Throwable cause) {
        super(message, cause);
        this.serverMessage = serverMessage == null ? "" : serverMessage.trim();
    }

    /**
     * @return the reply of the remote server, never null (may be empty)
     */
    public String getServerMessage() {
        return serverMessage;
    }

    @Override
    public String getLocalizedMessage() {
        if (serverMessage.isEmpty()) {
            return super.getMessage();
        }
        return super.getMessage() + " (" + serverMessage + ")";
    }
}
