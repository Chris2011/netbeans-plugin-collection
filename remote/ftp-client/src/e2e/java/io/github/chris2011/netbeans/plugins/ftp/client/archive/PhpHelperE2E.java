package io.github.chris2011.netbeans.plugins.ftp.client.archive;

import static io.github.chris2011.netbeans.plugins.ftp.client.e2e.E2ESupport.*;

import io.github.chris2011.netbeans.plugins.ftp.client.connection.FtpConnection;
import io.github.chris2011.netbeans.plugins.ftp.client.connection.Protocol;
import io.github.chris2011.netbeans.plugins.ftp.client.remote.FtpClient;
import io.github.chris2011.netbeans.plugins.ftp.client.remote.RemoteException;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import java.util.zip.GZIPOutputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

/**
 * PHP pack/unpack helper against a real PHP (built-in web server on 127.0.0.1) and the embedded FTP server
 * sharing the same document root. Runs once with and once without the zip extension.
 * In this package because {@link PhpArchiveHelper} is package private.
 * Property {@code e2ePhp}: php executable (default XAMPP, C:/xampp/php/php.exe; extensions from its ext folder).
 */
public final class PhpHelperE2E {

    static final String PHP = System.getProperty("e2ePhp", "C:/xampp/php/php.exe");
    static File root;

    public static void main(String[] args) throws Exception {
        if (!new File(PHP).canExecute()) {
            skip("PHP HELPER", "no php at " + PHP + ", set -Pe2ePhp=...");
        }
        Path work = prepare("work-php");
        root = work.resolve("root").toFile();
        root.mkdirs();
        int ftpPort = startAnonymousFtp(root, work, 0);

        run(ftpPort, true);   // with the zip extension
        run(ftpPort, false);  // without: clear message expected
        finish("PHP HELPER");
    }

    static void run(int ftpPort, boolean zipExtension) throws Exception {
        int httpPort;
        try (ServerSocket s = new ServerSocket(0)) {
            httpPort = s.getLocalPort();
        }
        String extDir = new File(new File(PHP).getParentFile(), "ext").getPath();
        List<String> cmd = new ArrayList<>(List.of(PHP, "-n", "-d", "extension_dir=" + extDir,
            "-d", "extension=bz2", "-d", "extension=mbstring"));
        if (zipExtension) {
            cmd.addAll(List.of("-d", "extension=zip"));
        }
        cmd.addAll(List.of("-S", "127.0.0.1:" + httpPort, "-t", root.getAbsolutePath()));
        Process server = new ProcessBuilder(cmd).redirectErrorStream(true)
            .redirectOutput(new File(root.getParentFile(), "php-" + zipExtension + ".log")).start();
        Thread.sleep(1500);

        FtpConnection c = new FtpConnection("php", "127.0.0.1", ftpPort, "anonymous", "x@y");
        c.setProtocol(Protocol.FTP);
        c.setWebUrl("http://127.0.0.1:" + httpPort);
        c.setWebRoot("/");
        FtpClient client = FtpClient.getInstance(c);
        client.connect();
        String tag = zipExtension ? "[zip] " : "[no zip] ";
        try {
            if (zipExtension) {
                withZip(client, tag);
            } else {
                withoutZip(client, tag);
            }
            common(client, tag);
        } finally {
            FtpClient.removeInstance(c);
            server.destroy();
        }
    }

    static void withZip(FtpClient client, String tag) throws Exception {
        fresh();
        check(tag + "zip pack", () -> {
            String msg = PhpArchiveHelper.compress(client, "/", List.of("site", "data.sql"), "archiv.zip",
                RemoteArchiver.Format.ZIP);
            try (ZipFile z = new ZipFile(new File(root, "archiv.zip"))) {
                assertTrue(z.getEntry("site/a.txt") != null && z.getEntry("site/sub/ä b.txt") != null
                    && z.getEntry("data.sql") != null, "zip entries " + names(z));
            }
            noHelperLeft();
            return msg;
        });
        check(tag + "zip unpack into subfolder", () -> {
            File x = new File(root, "x");
            x.mkdirs();
            try (ZipOutputStream out = new ZipOutputStream(new FileOutputStream(new File(x, "in.zip")))) {
                out.putNextEntry(new ZipEntry("dir/f.txt"));
                out.write("inhalt".getBytes(StandardCharsets.UTF_8));
                out.closeEntry();
            }
            String msg = PhpArchiveHelper.extract(client, "/x", "in.zip");
            assertTrue("inhalt".equals(Files.readString(new File(x, "dir/f.txt").toPath())), "extracted content");
            noHelperLeft();
            return msg;
        });
        check(tag + "zip slip refused", () -> {
            try (ZipOutputStream out = new ZipOutputStream(new FileOutputStream(new File(root, "evil.zip")))) {
                out.putNextEntry(new ZipEntry("../evil.txt"));
                out.write(1);
                out.closeEntry();
            }
            try {
                PhpArchiveHelper.extract(client, "/", "evil.zip");
                throw new AssertionError("zip slip was extracted");
            } catch (RemoteException e) {
                assertTrue(e.getServerMessage().contains("Unsafe path"), e.getServerMessage());
                assertTrue(!new File(root.getParentFile(), "evil.txt").exists(), "evil.txt written outside");
                noHelperLeft();
                return "refused: " + e.getServerMessage();
            }
        });
    }

    static void withoutZip(FtpClient client, String tag) throws Exception {
        fresh();
        check(tag + "missing zip extension reported", () -> {
            try {
                PhpArchiveHelper.compress(client, "/", List.of("site"), "a.zip", RemoteArchiver.Format.ZIP);
                throw new AssertionError("expected an error");
            } catch (RemoteException e) {
                assertTrue(e.getServerMessage().contains("zip"), e.getServerMessage());
                noHelperLeft();
                return e.getMessage() + " / " + e.getServerMessage();
            }
        });
    }

    static void common(FtpClient client, String tag) throws Exception {
        fresh();
        check(tag + "tar.gz pack and unpack", () -> {
            PhpArchiveHelper.compress(client, "/", List.of("site"), "backup.tar.gz", RemoteArchiver.Format.TAR_GZ);
            assertTrue(new File(root, "backup.tar.gz").length() > 0, "backup.tar.gz created");
            assertTrue(!new File(root, "backup.tar").exists(), "intermediate tar removed");
            deleteTree(new File(root, "site").toPath());
            String msg = PhpArchiveHelper.extract(client, "/", "backup.tar.gz");
            assertTrue("A".equals(Files.readString(new File(root, "site/a.txt").toPath())), "restored a.txt");
            assertTrue("B".equals(Files.readString(new File(root, "site/sub/ä b.txt").toPath())), "restored umlaut file");
            noHelperLeft();
            return msg;
        });
        check(tag + "gz unpack", () -> {
            try (GZIPOutputStream out = new GZIPOutputStream(new FileOutputStream(new File(root, "dump.sql.gz")))) {
                out.write("SELECT 1;".getBytes(StandardCharsets.UTF_8));
            }
            String msg = PhpArchiveHelper.extract(client, "/", "dump.sql.gz");
            assertTrue("SELECT 1;".equals(Files.readString(new File(root, "dump.sql").toPath())), "dump.sql");
            return msg;
        });
        check(tag + "wrong server folder gives a clear 404", () -> {
            new File(root, "other").mkdirs();
            client.getConnection().setWebRoot("/other"); // script lands in /other, URL still points to /
            try {
                PhpArchiveHelper.extract(client, "/", "dump.sql.gz");
                throw new AssertionError("expected 404");
            } catch (RemoteException e) {
                assertTrue(e.getMessage().contains("404"), e.getMessage());
                noHelperLeft();
                return e.getMessage();
            } finally {
                client.getConnection().setWebRoot("/");
            }
        });
    }

    // ------------------------------------------------------------------ helpers

    static void fresh() throws IOException {
        File[] all = root.listFiles();
        if (all != null) {
            for (File f : all) {
                deleteTree(f.toPath());
            }
        }
        new File(root, "site/sub").mkdirs();
        Files.writeString(new File(root, "site/a.txt").toPath(), "A");
        Files.writeString(new File(root, "site/sub/ä b.txt").toPath(), "B");
        Files.writeString(new File(root, "data.sql").toPath(), "-- sql");
    }

    static void noHelperLeft() throws IOException {
        try (Stream<Path> s = Files.walk(root.toPath())) {
            List<Path> left = s.filter(p -> p.getFileName().toString().startsWith(".nbftp-")).toList();
            assertTrue(left.isEmpty(), "helper script left on server: " + left);
        }
    }

    static String names(ZipFile z) {
        List<String> n = new ArrayList<>();
        z.stream().forEach(e -> n.add(e.getName()));
        return n.toString();
    }
}
