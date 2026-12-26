package io.github.chris2011.netbeans.plugins.ftp.client;

import io.github.chris2011.netbeans.plugins.ftp.client.connection.FtpConnection;
import io.github.chris2011.netbeans.plugins.ftp.client.connection.Protocol;
import java.io.File;
import java.nio.file.Files;
import java.util.List;
import java.util.UUID;
import org.apache.ftpserver.DataConnectionConfigurationFactory;
import org.apache.ftpserver.FtpServer;
import org.apache.ftpserver.FtpServerFactory;
import org.apache.ftpserver.listener.Listener;
import org.apache.ftpserver.listener.ListenerFactory;
import org.apache.ftpserver.ssl.SslConfigurationFactory;
import org.apache.ftpserver.usermanager.PropertiesUserManagerFactory;
import org.apache.ftpserver.usermanager.impl.BaseUser;
import org.apache.ftpserver.usermanager.impl.ConcurrentLoginPermission;
import org.apache.ftpserver.usermanager.impl.WritePermission;

/**
 * Writable FTP server on localhost for integration tests (throw-away user and password).
 */
public final class EmbeddedFtpServer implements AutoCloseable {

    public final File root;
    public final int port;
    public final String user = "test";
    public final String password = UUID.randomUUID().toString();
    /** PKCS12 keystore with the server certificate (CN/SAN 127.0.0.1), null without TLS. */
    public final File keystore;
    public static final String KEYSTORE_PASSWORD = "changeit";
    private final FtpServer server;

    public EmbeddedFtpServer() throws Exception {
        this(false);
    }

    /**
     * @param tls explicit FTPS (AUTH TLS) with a throw-away self-signed certificate
     */
    public EmbeddedFtpServer(boolean tls) throws Exception {
        File base = Files.createTempDirectory("ftp-it-").toFile();
        root = new File(base, "root");
        root.mkdirs();

        FtpServerFactory serverFactory = new FtpServerFactory();
        ListenerFactory listenerFactory = new ListenerFactory();
        listenerFactory.setServerAddress("127.0.0.1");
        listenerFactory.setPort(0);
        DataConnectionConfigurationFactory data = new DataConnectionConfigurationFactory();
        data.setPassiveAddress("127.0.0.1");
        if (tls) {
            keystore = new File(base, "server.p12");
            Process keytool = new ProcessBuilder(
                new File(System.getProperty("java.home"), "bin/keytool").getPath(),
                "-genkeypair", "-alias", "ftp", "-keyalg", "RSA", "-keysize", "2048", "-validity", "2",
                "-dname", "CN=127.0.0.1", "-ext", "san=ip:127.0.0.1", "-storetype", "PKCS12",
                "-keystore", keystore.getPath(), "-storepass", KEYSTORE_PASSWORD, "-keypass", KEYSTORE_PASSWORD)
                .redirectErrorStream(true).start();
            if (keytool.waitFor() != 0) {
                throw new IllegalStateException(new String(keytool.getInputStream().readAllBytes()));
            }
            SslConfigurationFactory ssl = new SslConfigurationFactory();
            ssl.setKeystoreFile(keystore);
            ssl.setKeystoreType("PKCS12");
            ssl.setKeystorePassword(KEYSTORE_PASSWORD);
            ssl.setKeyPassword(KEYSTORE_PASSWORD);
            listenerFactory.setSslConfiguration(ssl.createSslConfiguration());
            listenerFactory.setImplicitSsl(false);
            data.setSslConfiguration(ssl.createSslConfiguration());
        } else {
            keystore = null;
        }
        listenerFactory.setDataConnectionConfiguration(data.createDataConnectionConfiguration());
        serverFactory.addListener("default", listenerFactory.createListener());

        PropertiesUserManagerFactory users = new PropertiesUserManagerFactory();
        File usersFile = new File(base, "users.properties");
        usersFile.createNewFile();
        users.setFile(usersFile);
        BaseUser account = new BaseUser();
        account.setName(user);
        account.setPassword(password);
        account.setHomeDirectory(root.getAbsolutePath());
        account.setAuthorities(List.of(new WritePermission(), new ConcurrentLoginPermission(10, 10)));
        serverFactory.setUserManager(users.createUserManager());
        serverFactory.getUserManager().save(account);

        server = serverFactory.createServer();
        server.start();
        port = ((Listener) serverFactory.getListener("default")).getPort();
    }

    public FtpConnection connection() {
        FtpConnection connection = new FtpConnection("it", "127.0.0.1", port, user, password);
        connection.setProtocol(Protocol.FTP);
        connection.setPassiveMode(true);
        return connection;
    }

    /** Keeps tests away from the real ~/.netbeans/ftp-client configuration. */
    public static void isolateUserHome() throws Exception {
        System.setProperty("user.home", Files.createTempDirectory("ftp-it-home-").toString());
    }

    @Override
    public void close() {
        server.stop();
    }
}
