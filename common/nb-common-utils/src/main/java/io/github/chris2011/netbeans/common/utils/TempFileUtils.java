package io.github.chris2011.netbeans.common.utils;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/** Utilities for creating stable temp file paths, e.g. for remote file caching. */
public final class TempFileUtils {

    private TempFileUtils() {}

    /** Sanitizes "user@host" into a string safe for filesystem use. */
    public static String sanitizeHost(String username, String host) {
        return (username + "@" + host).replaceAll("[^a-zA-Z0-9@._-]", "_");
    }

    /**
     * Returns (and creates) a stable directory under the system temp dir.
     * Pattern: {@code <tmpdir>/<appDir>/<subPath>}
     */
    public static Path stableDir(String appDir, String subPath) throws IOException {
        String rel = subPath.startsWith("/") ? subPath.substring(1) : subPath;
        Path p = Paths.get(System.getProperty("java.io.tmpdir"), appDir, rel);
        Files.createDirectories(p);
        return p;
    }

    /**
     * Returns (and creates) a stable file path under the system temp dir,
     * ensuring the parent directory exists.
     * Pattern: {@code <tmpdir>/<appDir>/<subPath>}
     */
    public static Path stableFile(String appDir, String subPath) throws IOException {
        String rel = subPath.startsWith("/") ? subPath.substring(1) : subPath;
        Path p = Paths.get(System.getProperty("java.io.tmpdir"), appDir, rel);
        Files.createDirectories(p.getParent());
        return p;
    }
}
