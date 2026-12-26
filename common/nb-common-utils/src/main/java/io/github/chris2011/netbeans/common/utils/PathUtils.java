package io.github.chris2011.netbeans.common.utils;

/** Remote/filesystem path utility methods. */
public final class PathUtils {

    private PathUtils() {}

    /** Returns the last segment of a path, or "/" for root. */
    public static String lastName(String path) {
        if (path == null || path.isEmpty() || "/".equals(path)) return "/";
        String p = path.endsWith("/") ? path.substring(0, path.length() - 1) : path;
        int slash = p.lastIndexOf('/');
        return slash >= 0 ? p.substring(slash + 1) : p;
    }

    /** Removes duplicate slashes and trailing slashes (except root). */
    public static String normalize(String path) {
        if (path == null || path.trim().isEmpty()) return "/";
        String p = path.trim();
        while (p.contains("//")) p = p.replace("//", "/");
        while (p.length() > 1 && p.endsWith("/")) p = p.substring(0, p.length() - 1);
        return p;
    }

    /** Joins parent + child, handling root correctly. */
    public static String join(String parent, String child) {
        return "/".equals(parent) ? "/" + child : parent + "/" + child;
    }

    /** Returns the parent path, or "/" if already at root. */
    public static String parent(String path) {
        if (path == null || "/".equals(path)) return "/";
        int slash = path.lastIndexOf('/');
        return slash <= 0 ? "/" : path.substring(0, slash);
    }

    /** Returns the file extension (without dot), lower-cased, or "" if none. */
    public static String extension(String filename) {
        if (filename == null) return "";
        int dot = filename.lastIndexOf('.');
        return (dot > 0 && dot < filename.length() - 1)
                ? filename.substring(dot + 1).toLowerCase() : "";
    }

    /** Minimal HTML escaping for display in NetBeans HTML labels. */
    public static String htmlEscape(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
