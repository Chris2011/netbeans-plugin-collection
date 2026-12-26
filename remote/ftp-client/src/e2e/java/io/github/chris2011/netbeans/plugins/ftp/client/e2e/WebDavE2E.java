package io.github.chris2011.netbeans.plugins.ftp.client.e2e;

import static io.github.chris2011.netbeans.plugins.ftp.client.e2e.E2ESupport.*;

import io.github.chris2011.netbeans.plugins.ftp.client.connection.FtpConnection;
import io.github.chris2011.netbeans.plugins.ftp.client.connection.Protocol;
import io.github.chris2011.netbeans.plugins.ftp.client.remote.FtpClient;
import io.github.chris2011.netbeans.plugins.ftp.client.remote.FtpFile;
import io.github.chris2011.netbeans.plugins.ftp.client.remote.RemoteException;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * WebDAV client against a real Apache httpd with mod_dav and Basic auth on 127.0.0.1, DAV share below
 * /dav. Uses the httpd binaries of an Apache installation with its own minimal config; the installation
 * itself is not changed. Property {@code e2eApache}: Apache folder (default XAMPP, C:/xampp/apache).
 */
public final class WebDavE2E {

    // shortcut: expects the Windows/XAMPP layout (bin/httpd.exe, modules/*.so); other layouts need the path adapted
    static final String APACHE = System.getProperty("e2eApache", "C:/xampp/apache");

    public static void main(String[] args) throws Exception {
        if (!new File(APACHE, "bin/httpd.exe").isFile()) {
            skip("WEBDAV", "no Apache httpd at " + APACHE + ", set -Pe2eApache=...");
        }
        Path work = prepare("work-dav");
        Path share = Files.createDirectories(work.resolve("share"));
        Files.createDirectories(work.resolve("logs"));
        Files.writeString(share.resolve("vorhanden.txt"), "da");

        String password = UUID.randomUUID().toString();
        Process htpasswd = new ProcessBuilder(APACHE + "/bin/htpasswd.exe", "-cbB",
            work.resolve("users").toString(), "test", password).redirectErrorStream(true).start();
        htpasswd.getInputStream().readAllBytes();
        assertTrue(htpasswd.waitFor() == 0, "htpasswd");

        int port;
        try (ServerSocket s = new ServerSocket(0)) {
            port = s.getLocalPort();
        }
        String w = work.toString().replace('\\', '/');
        String conf = String.join("\n",
            "ServerRoot \"" + APACHE + "\"",
            "Listen 127.0.0.1:" + port,
            "ServerName 127.0.0.1",
            "LoadModule alias_module modules/mod_alias.so",
            "LoadModule auth_basic_module modules/mod_auth_basic.so",
            "LoadModule authn_core_module modules/mod_authn_core.so",
            "LoadModule authn_file_module modules/mod_authn_file.so",
            "LoadModule authz_core_module modules/mod_authz_core.so",
            "LoadModule authz_user_module modules/mod_authz_user.so",
            "LoadModule dav_module modules/mod_dav.so",
            "LoadModule dav_fs_module modules/mod_dav_fs.so",
            "LoadModule mime_module modules/mod_mime.so",
            "LoadModule dir_module modules/mod_dir.so",
            "PidFile \"" + w + "/httpd.pid\"",
            "ErrorLog \"" + w + "/logs/error.log\"",
            "DocumentRoot \"" + w + "/share\"",
            "DavLockDB \"" + w + "/davlock\"",
            "Alias /dav \"" + w + "/share\"",
            "<Directory \"" + w + "/share\">",
            "  Dav On",
            "  Options None",
            "  AuthType Basic",
            "  AuthName dav",
            "  AuthUserFile \"" + w + "/users\"",
            "  Require valid-user",
            "</Directory>", "");
        Path confFile = work.resolve("httpd.conf");
        Files.writeString(confFile, conf);
        Process httpd = new ProcessBuilder(APACHE + "/bin/httpd.exe", "-f", confFile.toString())
            .redirectErrorStream(true).redirectOutput(work.resolve("logs/out.log").toFile()).start();
        Thread.sleep(2500);
        if (!httpd.isAlive()) {
            System.out.println(Files.readString(work.resolve("logs/out.log")));
            throw new IllegalStateException("httpd did not start");
        }

        FtpConnection c = new FtpConnection("dav", "127.0.0.1/dav", port, "test", password);
        c.setProtocol(Protocol.WEBDAV_HTTP);
        FtpClient client = FtpClient.getInstance(c);
        try {
            check("connect and list (base path, own entry skipped)", () -> {
                client.connect();
                List<String> names = names(client.listFiles("/"));
                assertTrue(names.equals(List.of("vorhanden.txt")), "listing " + names);
                return names;
            });
            check("special characters, rename (MOVE), recursive delete", () -> {
                client.createDirectory("/ordner mit ä");
                client.uploadFile("/ordner mit ä/datei #1 ä+b.txt", in("hallo dav"));
                FtpFile f = find(client, "/ordner mit ä", "datei #1 ä+b.txt");
                assertTrue(f != null && f.getSize() == 9, "uploaded " + f + " in " + names(client.listFiles("/ordner mit ä")));
                assertTrue(Files.exists(share.resolve("ordner mit ä/datei #1 ä+b.txt")), "file on disk with real name");
                client.rename("/ordner mit ä/datei #1 ä+b.txt", "/ordner mit ä/neu ü.txt");
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                client.downloadFile("/ordner mit ä/neu ü.txt", out);
                assertTrue("hallo dav".equals(out.toString(StandardCharsets.UTF_8)), "content " + out);
                client.deleteDirectory("/ordner mit ä");
                assertTrue(!Files.exists(share.resolve("ordner mit ä")), "folder deleted");
                return null;
            });
            check("404 reported", () -> {
                try {
                    client.downloadFile("/fehlt.txt", new ByteArrayOutputStream());
                    throw new AssertionError("expected 404");
                } catch (RemoteException e) {
                    assertTrue(e.getServerMessage().contains("404"), e.getServerMessage());
                    return e.getMessage() + " / " + e.getServerMessage();
                }
            });
            check("wrong password reported", () -> {
                FtpConnection bad = new FtpConnection("bad", "127.0.0.1/dav", port, "test", "falsch");
                bad.setProtocol(Protocol.WEBDAV_HTTP);
                try {
                    FtpClient.getInstance(bad).connect();
                    throw new AssertionError("expected 401");
                } catch (RemoteException e) {
                    assertTrue(e.getServerMessage().contains("401"), e.getServerMessage());
                    return e.getServerMessage();
                } finally {
                    FtpClient.removeInstance(bad);
                }
            });
            check("transfer connection", () -> {
                FtpClient session = client.openTransferClient();
                byte[] data = new byte[3 * 1024 * 1024];
                session.uploadFile("/big.bin", new ByteArrayInputStream(data));
                client.closeTransferClient(session);
                assertTrue(client.isConnected(), "main connection still up");
                assertTrue(find(client, "/", "big.bin").getSize() == data.length, "size");
                return null;
            });
        } finally {
            FtpClient.removeInstance(c);
            httpd.destroy();
            // httpd.exe on Windows starts a child process; stop it via the pid file as well
            Path pid = work.resolve("httpd.pid");
            if (Files.exists(pid)) {
                ProcessHandle.of(Long.parseLong(Files.readString(pid).trim())).ifPresent(ProcessHandle::destroy);
            }
            ProcessHandle.current().descendants().forEach(ProcessHandle::destroy);
        }
        finish("WEBDAV");
    }

    static ByteArrayInputStream in(String s) {
        return new ByteArrayInputStream(s.getBytes(StandardCharsets.UTF_8));
    }

    static List<String> names(List<FtpFile> files) {
        return files.stream().map(FtpFile::getName).sorted().collect(Collectors.toList());
    }

    static FtpFile find(FtpClient client, String dir, String name) throws IOException {
        return client.listFiles(dir).stream().filter(f -> f.getName().equals(name)).findFirst().orElse(null);
    }
}
