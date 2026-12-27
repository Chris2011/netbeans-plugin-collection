package io.github.chris2011.netbeans.plugins.nbsshfs.internal;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

public final class TempFileUtils {

    private TempFileUtils() {}

    public static String sanitizeHost(String username, String host) {
        return (username + "@" + host).replaceAll("[^a-zA-Z0-9@._-]", "_");
    }

    public static Path stableDir(String appDir, String subPath) throws IOException {
        String rel = subPath.startsWith("/") ? subPath.substring(1) : subPath;
        Path p = Paths.get(System.getProperty("java.io.tmpdir"), appDir, rel);
        Files.createDirectories(p);
        return p;
    }

    public static Path stableFile(String appDir, String subPath) throws IOException {
        String rel = subPath.startsWith("/") ? subPath.substring(1) : subPath;
        Path p = Paths.get(System.getProperty("java.io.tmpdir"), appDir, rel);
        Files.createDirectories(p.getParent());
        return p;
    }
}
