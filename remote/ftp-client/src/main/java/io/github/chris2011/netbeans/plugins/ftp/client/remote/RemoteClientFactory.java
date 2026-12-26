package io.github.chris2011.netbeans.plugins.ftp.client.remote;

import io.github.chris2011.netbeans.plugins.ftp.client.connection.FtpConnection;
import io.github.chris2011.netbeans.plugins.ftp.client.connection.Protocol;
import io.github.chris2011.netbeans.plugins.ftp.client.remote.ftp.BaseFtpClient;
import io.github.chris2011.netbeans.plugins.ftp.client.remote.gdrive.GoogleDriveClient;
import io.github.chris2011.netbeans.plugins.ftp.client.remote.sftp.SftpClient;
import io.github.chris2011.netbeans.plugins.ftp.client.remote.smb.SmbClient;
import io.github.chris2011.netbeans.plugins.ftp.client.remote.webdav.WebDavClient;

import java.io.IOException;

/**
 * Factory for creating appropriate RemoteClient instances based on protocol
 */
public class RemoteClientFactory {

    /**
     * Create a RemoteClient for the given connection
     *
     * @param connection the connection configuration
     * @return a RemoteClient instance
     * @throws IOException if the protocol is not supported
     */
    public static RemoteClient createClient(FtpConnection connection) throws IOException {
        Protocol protocol = connection.getProtocol();

        switch (protocol) {
            case FTP:
                return new BaseFtpClient(connection, false);

            case FTPS:
                return new BaseFtpClient(connection, true);

            case SFTP:
                return new SftpClient(connection);

            case WEBDAV_HTTP:
            case WEBDAV_HTTPS:
                return new WebDavClient(connection);

            case SMB:
                return new SmbClient(connection);

            case GOOGLE_DRIVE:
                return new GoogleDriveClient(connection);

            default:
                throw new IOException("Unknown or unsupported protocol: " + protocol);
        }
    }
}
