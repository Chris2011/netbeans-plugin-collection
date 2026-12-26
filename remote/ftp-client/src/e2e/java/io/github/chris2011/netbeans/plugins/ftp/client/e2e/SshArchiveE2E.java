package io.github.chris2011.netbeans.plugins.ftp.client.e2e;

import static io.github.chris2011.netbeans.plugins.ftp.client.e2e.E2ESupport.*;

import io.github.chris2011.netbeans.plugins.ftp.client.archive.RemoteArchiver;
import io.github.chris2011.netbeans.plugins.ftp.client.connection.FtpConnection;
import io.github.chris2011.netbeans.plugins.ftp.client.connection.Protocol;
import io.github.chris2011.netbeans.plugins.ftp.client.remote.FtpClient;
import io.github.chris2011.netbeans.plugins.ftp.client.remote.FtpFile;
import java.awt.Dialog;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import javax.swing.JComboBox;
import javax.swing.SwingUtilities;
import javax.swing.text.JTextComponent;
import org.apache.sshd.common.file.virtualfs.VirtualFileSystemFactory;
import org.apache.sshd.server.Environment;
import org.apache.sshd.server.ExitCallback;
import org.apache.sshd.server.SshServer;
import org.apache.sshd.server.channel.ChannelSession;
import org.apache.sshd.server.command.Command;
import org.apache.sshd.server.keyprovider.SimpleGeneratorHostKeyProvider;
import org.apache.sshd.sftp.server.SftpSubsystemFactory;
import org.netbeans.jemmy.operators.JComboBoxOperator;

/**
 * Packing/unpacking through SSH: the embedded SSH server runs the commands in bash (on Windows Git Bash,
 * which has tar, gzip and unzip but no zip - used for the "program missing" message).
 * Property {@code e2eBash}: path of bash.
 */
public final class SshArchiveE2E {

    static final boolean WINDOWS = File.separatorChar == '\\';
    static final String BASH = System.getProperty("e2eBash",
        WINDOWS ? "C:/Program Files/Git/bin/bash.exe" : "/bin/bash");
    static Path root;

    public static void main(String[] args) throws Exception {
        if (!new File(BASH).canExecute()) {
            skip("SSH ARCHIVE", "no bash at " + BASH + ", set -Pe2eBash=...");
        }
        Path work = prepare("work-ssh");
        root = Files.createDirectories(work.resolve("root"));
        String rootUnix = toUnix(root);

        String password = UUID.randomUUID().toString();
        SshServer sshd = SshServer.setUpDefaultServer();
        sshd.setHost("127.0.0.1");
        sshd.setPort(0);
        sshd.setKeyPairProvider(new SimpleGeneratorHostKeyProvider(work.resolve("hostkey.ser")));
        sshd.setPasswordAuthenticator((u, p, s) -> "test".equals(u) && password.equals(p));
        sshd.setSubsystemFactories(List.of(new SftpSubsystemFactory()));
        sshd.setFileSystemFactory(new VirtualFileSystemFactory(root));
        // server paths are relative to the virtual root: map "cd '/..." to the real folder
        sshd.setCommandFactory((channel, command) -> new BashCommand(command.replace("cd '/", "cd '" + rootUnix + "/")));
        sshd.start();

        // host key confirmation is covered in detail by SftpE2E
        FtpConnection c = new FtpConnection("ssh", "127.0.0.1", sshd.getPort(), "test", password);
        c.setProtocol(Protocol.SFTP);
        FtpClient client = FtpClient.getInstance(c);
        Thread connect = new Thread(() -> {
            try {
                client.connect();
            } catch (IOException e) {
                e.printStackTrace();
            }
        });
        connect.start();
        push(button(waitForDialog("host key", 15000), "Ja", "Yes"));
        connect.join(20000);

        try {
            check("unpack tar.gz", () -> {
                Files.createDirectories(root.resolve("dl"));
                writeTarGz(root.resolve("dl/site.tar.gz"));
                RemoteArchiver.extract(client, file(client, "/dl", "site.tar.gz"), dir -> { });
                waitFor("site/index.html", () -> Files.exists(root.resolve("dl/site/index.html")), 15000);
                return Files.readString(root.resolve("dl/site/index.html"));
            });
            check("unpack zip (unzip)", () -> {
                try (ZipOutputStream out = new ZipOutputStream(new FileOutputStream(root.resolve("dl/a.zip").toFile()))) {
                    out.putNextEntry(new ZipEntry("z/inhalt.txt"));
                    out.write("zip!".getBytes(StandardCharsets.UTF_8));
                    out.closeEntry();
                }
                RemoteArchiver.extract(client, file(client, "/dl", "a.zip"), dir -> { });
                waitFor("z/inhalt.txt", () -> Files.exists(root.resolve("dl/z/inhalt.txt")), 15000);
                return null;
            });
            check("pack tar.gz via dialog", () -> {
                List<FtpFile> sel = List.of(file(client, "/dl", "site"), file(client, "/dl", "z"));
                SwingUtilities.invokeLater(() -> RemoteArchiver.compress(client, "/dl", sel, dir -> { }));
                Dialog d = waitForDialog("Pack on", 10000);
                JComboBox<?> combo = find(d, JComboBox.class, x -> true);
                new JComboBoxOperator(combo).selectItem(indexOf(combo, ".tar.gz"));
                pause();
                JTextComponent name = find(d, JTextComponent.class, x -> true);
                SwingUtilities.invokeAndWait(() -> name.setText("backup"));
                pause();
                push(button(d, "OK"));
                waitFor("backup.tar.gz", () -> Files.exists(root.resolve("dl/backup.tar.gz")), 15000);
                Process list = new ProcessBuilder(BASH, "-c", "tar -tzf '" + rootUnix + "/dl/backup.tar.gz'")
                    .redirectErrorStream(true).start();
                String entries = new String(list.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
                assertTrue(entries.contains("site/index.html") && entries.contains("z/inhalt.txt"), "entries: " + entries);
                return entries.replace('\n', ' ').trim();
            });
            check("missing zip program is reported", () -> {
                List<FtpFile> sel = List.of(file(client, "/dl", "site"));
                SwingUtilities.invokeLater(() -> RemoteArchiver.compress(client, "/dl", sel, dir -> { }));
                Dialog d = waitForDialog("Pack on", 10000);
                push(button(d, "OK")); // ZIP is the default format
                Dialog msg = waitForDialog("Not available", 15000);
                String text = allText(msg);
                push(button(msg, "OK"));
                // shortcut: expects a bash without zip (Git Bash); with zip installed this check fails
                assertTrue(text.contains("'zip'"), text);
                return text;
            });
            check("server error output is shown", () -> {
                Files.writeString(root.resolve("dl/kaputt.tar.gz"), "kein archiv");
                RemoteArchiver.extract(client, file(client, "/dl", "kaputt.tar.gz"), dir -> { });
                Dialog msg = waitForDialog("Server error", 15000);
                String text = allText(msg);
                push(button(msg, "OK"));
                assertTrue(text.contains("gzip") || text.contains("tar"), text);
                return text;
            });
        } finally {
            FtpClient.removeInstance(c);
            sshd.stop();
        }
        finish("SSH ARCHIVE");
    }

    /** Runs an exec request in bash. */
    static final class BashCommand implements Command, Runnable {
        private final String command;
        private OutputStream out;
        private OutputStream err;
        private ExitCallback exit;

        BashCommand(String command) {
            this.command = command;
        }

        @Override
        public void setInputStream(InputStream in) {
        }

        @Override
        public void setOutputStream(OutputStream out) {
            this.out = out;
        }

        @Override
        public void setErrorStream(OutputStream err) {
            this.err = err;
        }

        @Override
        public void setExitCallback(ExitCallback callback) {
            this.exit = callback;
        }

        @Override
        public void start(ChannelSession channel, Environment env) {
            new Thread(this, "bash-exec").start();
        }

        @Override
        public void destroy(ChannelSession channel) {
        }

        @Override
        public void run() {
            int code = 1;
            try {
                // via stdin: Windows mangles double quotes in command line arguments
                Process p = new ProcessBuilder(BASH, "-s").start();
                try (OutputStream stdin = p.getOutputStream()) {
                    stdin.write(command.getBytes(StandardCharsets.UTF_8));
                }
                byte[] o = p.getInputStream().readAllBytes();
                byte[] e = p.getErrorStream().readAllBytes();
                code = p.waitFor();
                out.write(o);
                out.flush();
                err.write(e);
                err.flush();
            } catch (Exception ex) {
                ex.printStackTrace();
            } finally {
                exit.onExit(code);
            }
        }
    }

    // ------------------------------------------------------------------ helpers

    static void writeTarGz(Path target) throws Exception {
        Path src = root.resolve("tmp-src/site");
        Files.createDirectories(src);
        Files.writeString(src.resolve("index.html"), "<h1>Hallo</h1>");
        Process p = new ProcessBuilder(BASH, "-c",
            "cd '" + toUnix(root.resolve("tmp-src")) + "' && tar -czf '" + toUnix(target) + "' site")
            .redirectErrorStream(true).start();
        p.getInputStream().readAllBytes();
        assertTrue(p.waitFor() == 0, "tar creation");
        deleteTree(root.resolve("tmp-src"));
    }

    /** Path as bash sees it: C:\x\y becomes /c/x/y on Windows. */
    static String toUnix(Path p) {
        String s = p.toAbsolutePath().toString();
        if (!WINDOWS) {
            return s;
        }
        s = s.replace('\\', '/');
        return "/" + Character.toLowerCase(s.charAt(0)) + s.substring(2);
    }

    static FtpFile file(FtpClient client, String dir, String name) throws IOException {
        return client.listFiles(dir).stream().filter(f -> f.getName().equals(name)).findFirst()
            .orElseThrow(() -> new IllegalStateException(name + " not in " + dir));
    }

    static int indexOf(JComboBox<?> combo, String part) throws Exception {
        AtomicReference<Integer> r = new AtomicReference<>(-1);
        SwingUtilities.invokeAndWait(() -> {
            for (int i = 0; i < combo.getItemCount(); i++) {
                if (String.valueOf(combo.getItemAt(i)).contains(part)) {
                    r.set(i);
                    return;
                }
            }
        });
        assertTrue(r.get() >= 0, "format " + part);
        return r.get();
    }
}
