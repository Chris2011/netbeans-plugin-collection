package io.github.chris2011.netbeans.plugins.android.preview;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.net.URLConnection;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.function.IntConsumer;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** The renderer of Android Studio. It is too large to come with the plugin, so the user downloads it once. */
final class PreviewLibraries {

    /** Changes with the list, so that a newer plugin does not take the files of an older one. */
    private static final String VERSION = "16.1.0-jdk17-1";
    private static final int TIMEOUT_MS = 30_000;

    record Library(String system, String sha256, long size, String address) {

        String fileName() {
            return address.substring(address.lastIndexOf('/') + 1);
        }
    }

    private final Path folder;
    private final List<Library> libraries;

    PreviewLibraries(File userDirectory) {
        this(userDirectory.toPath().resolve("android-preview").resolve(VERSION), ofThisSystem(all(), system()));
    }

    PreviewLibraries(Path folder, List<Library> libraries) {
        this.folder = folder;
        this.libraries = libraries;
    }

    static List<Library> all() {
        try (InputStream list = PreviewLibraries.class.getResourceAsStream("preview-libraries.txt")) {
            return new String(list.readAllBytes(), StandardCharsets.UTF_8).lines().filter(line -> !line.startsWith("#")).map(line -> {
                String[] parts = line.split(" ");
                return new Library(parts[0], parts[1], Long.parseLong(parts[2]), parts[3]);
            }).toList();
        } catch (IOException ex) {
            throw new IllegalStateException(ex);
        }
    }

    static List<Library> ofThisSystem(List<Library> libraries, String system) {
        return libraries.stream().filter(library -> library.system().equals("any") || library.system().equals(system)).toList();
    }

    private static String system() {
        String name = System.getProperty("os.name").toLowerCase(Locale.ROOT);
        if (name.contains("win")) {
            return "windows";
        }
        return !name.contains("mac") ? "linux" : System.getProperty("os.arch").equals("aarch64") ? "mac-arm64" : "mac-x64";
    }

    boolean isReady() {
        return Files.exists(folder.resolve("ready"));
    }

    int megabytes() {
        return (int) (libraries.stream().mapToLong(Library::size).sum() / 1_000_000);
    }

    /** Folders for the arguments of RenderServer. */
    File data() {
        return folder.resolve("data").toFile();
    }

    File systemResources() {
        return folder.resolve("res").toFile();
    }

    String classPath() {
        return String.join(File.pathSeparator, libraries.stream().map(library -> folder.resolve(library.fileName()))
                .filter(Files::exists).map(Path::toString).toList());
    }

    /** @param progress is told how many megabytes have arrived */
    synchronized void download(IntConsumer progress) throws IOException {
        if (isReady()) {
            return; // another editor was faster
        }
        Files.createDirectories(folder);
        long arrived = 0;
        List<Path> archives = new ArrayList<>();
        for (Library library : libraries) {
            Path file = folder.resolve(library.fileName());
            if (!Files.exists(file)) { // one of an earlier attempt is complete: only then it gets this name
                download(library, file, arrived, progress);
            }
            arrived += library.size();
            progress.accept((int) (arrived / 1_000_000));
            if (library.fileName().startsWith("layoutlib-runtime")) {
                unpack(file, "data/");
                archives.add(file);
            } else if (library.fileName().startsWith("layoutlib-resources")) {
                unpack(file, "res/");
                archives.add(file);
            }
        }
        Files.writeString(folder.resolve("ready"), "");
        for (Path archive : archives) {
            Files.delete(archive);
        }
    }

    private static void download(Library library, Path target, long before, IntConsumer progress) throws IOException {
        Path part = target.resolveSibling(target.getFileName() + ".part");
        URLConnection connection = URI.create(library.address()).toURL().openConnection();
        connection.setConnectTimeout(TIMEOUT_MS);
        connection.setReadTimeout(TIMEOUT_MS);
        MessageDigest digest = sha256();
        try (InputStream in = new DigestInputStream(connection.getInputStream(), digest); OutputStream out = Files.newOutputStream(part)) {
            byte[] buffer = new byte[1 << 16];
            long arrived = before;
            for (int count = in.read(buffer); count >= 0; count = in.read(buffer)) {
                out.write(buffer, 0, count);
                arrived += count;
                progress.accept((int) (arrived / 1_000_000));
            }
        }
        if (!HexFormat.of().formatHex(digest.digest()).equals(library.sha256())) {
            Files.delete(part);
            throw new IOException("Wrong checksum: " + library.address());
        }
        Files.move(part, target, StandardCopyOption.REPLACE_EXISTING);
    }

    private static MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private void unpack(Path archive, String prefix) throws IOException {
        try (ZipFile zip = new ZipFile(archive.toFile())) {
            for (Enumeration<? extends ZipEntry> entries = zip.entries(); entries.hasMoreElements();) {
                ZipEntry entry = entries.nextElement();
                Path target = folder.resolve(entry.getName()).normalize();
                if (entry.isDirectory() || !entry.getName().startsWith(prefix) || !target.startsWith(folder) || isUseless(entry.getName())) {
                    continue;
                }
                Files.createDirectories(target.getParent());
                try (InputStream in = zip.getInputStream(entry)) {
                    if (entry.getName().startsWith("res/values/")) { // <java-symbol> is for the build of Android, the parser refuses it
                        String text = new String(in.readAllBytes(), StandardCharsets.UTF_8);
                        Files.writeString(target, text.replaceAll("<java-symbol[^>]*/>", ""));
                    } else {
                        Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
                    }
                }
            }
        }
    }

    /** Lists of fixed ids, which the parser refuses, and pictures for screens nobody has: they double the time to start. */
    private static boolean isUseless(String name) {
        return name.startsWith("res/values/public-") || name.matches("res/drawable[^/]*-ldpi[^/]*/.*");
    }
}
