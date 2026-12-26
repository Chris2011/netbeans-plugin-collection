package io.github.chris2011.netbeans.plugins.ftp.client.remote.ftp;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import io.github.chris2011.netbeans.plugins.ftp.client.EmbeddedFtpServer;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.FileInputStream;
import java.io.InputStream;
import java.security.KeyStore;
import java.util.Random;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManagerFactory;
import org.apache.commons.net.ftp.FTP;
import org.apache.commons.net.ftp.FTPFile;
import org.junit.Test;

/**
 * Protected (PROT P) data connections through {@link TlsEngineSocket}: upload and download of
 * a larger file must arrive complete (incl. TLS close at the end of an upload).
 */
public class FtpsDataConnectionTest {

    @Test
    public void uploadDownloadListOverTls() throws Exception {
        EmbeddedFtpServer.isolateUserHome();
        try (EmbeddedFtpServer server = new EmbeddedFtpServer(true)) {
            KeyStore trust = KeyStore.getInstance("PKCS12");
            try (InputStream in = new FileInputStream(server.keystore)) {
                trust.load(in, EmbeddedFtpServer.KEYSTORE_PASSWORD.toCharArray());
            }
            TrustManagerFactory tmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
            tmf.init(trust);
            SSLContext context = SSLContext.getInstance("TLS");
            context.init(null, tmf.getTrustManagers(), null);

            SessionReuseFtpsClient ftps = SessionReuseFtpsClient.create(context);
            ftps.connect("127.0.0.1", server.port);
            assertTrue(ftps.login(server.user, server.password));
            ftps.execPBSZ(0);
            ftps.execPROT("P");
            ftps.enterLocalPassiveMode();
            ftps.setFileType(FTP.BINARY_FILE_TYPE);

            byte[] data = new byte[3 * 1024 * 1024 + 123];
            new Random(42).nextBytes(data);
            assertTrue(ftps.getReplyString(), ftps.storeFile("/big.bin", new ByteArrayInputStream(data)));

            FTPFile[] files = ftps.listFiles("/");
            assertEquals(1, files.length);
            assertEquals(data.length, files[0].getSize());

            ByteArrayOutputStream back = new ByteArrayOutputStream();
            assertTrue(ftps.getReplyString(), ftps.retrieveFile("/big.bin", back));
            assertArrayEquals(data, back.toByteArray());
            ftps.logout();
            ftps.disconnect();
        }
    }
}
