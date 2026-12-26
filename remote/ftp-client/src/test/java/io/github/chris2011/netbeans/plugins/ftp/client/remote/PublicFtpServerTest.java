package io.github.chris2011.netbeans.plugins.ftp.client.remote;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

import io.github.chris2011.netbeans.plugins.ftp.client.EmbeddedFtpServer;
import io.github.chris2011.netbeans.plugins.ftp.client.connection.FtpConnection;
import io.github.chris2011.netbeans.plugins.ftp.client.connection.Protocol;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;
import org.junit.BeforeClass;
import org.junit.Test;

/**
 * Read-only checks against the public test server test.rebex.net (anonymous login).
 * Needs internet, so it only runs with the environment variable FTP_PUBLIC_IT=1.
 */
public class PublicFtpServerTest {

    private static final String HOST = "test.rebex.net";

    @BeforeClass
    public static void onlyWhenEnabled() throws Exception {
        assumeTrue("set FTP_PUBLIC_IT=1 to run", "1".equals(System.getenv("FTP_PUBLIC_IT")));
        EmbeddedFtpServer.isolateUserHome();
    }

    private static FtpConnection anonymous(Protocol protocol) {
        FtpConnection connection = new FtpConnection("rebex", HOST, 21, "anonymous", "anonymous@");
        connection.setProtocol(protocol);
        connection.setPassiveMode(true);
        return connection;
    }

    private static void listAndDownload(FtpConnection connection) throws IOException {
        FtpClient client = FtpClient.getInstance(connection);
        try {
            client.connect();
            List<FtpFile> files = client.listFiles("/");
            FtpFile readme = files.stream().filter(f -> f.getName().equalsIgnoreCase("readme.txt"))
                .findFirst().orElse(null);
            assertNotNull("readme.txt expected in " + files, readme);

            // download on the separate transfer connection while browsing goes on
            FtpClient session = client.openTransferClient();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            session.downloadFile(readme.getPath(), out);
            assertTrue(client.listFiles("/pub").size() >= 0);
            client.closeTransferClient(session);

            assertTrue("readme.txt is empty", out.size() > 0);
            assertTrue(client.isConnected());
        } finally {
            FtpClient.removeInstance(connection);
        }
    }

    @Test
    public void plainFtp() throws IOException {
        listAndDownload(anonymous(Protocol.FTP));
    }

    /** Explicit TLS incl. protected data channel (PROT P). */
    @Test
    public void ftpsExplicitTls() throws IOException {
        listAndDownload(anonymous(Protocol.FTPS));
    }
}
