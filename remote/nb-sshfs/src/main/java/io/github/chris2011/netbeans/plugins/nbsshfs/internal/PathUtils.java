package io.github.chris2011.netbeans.plugins.nbsshfs.internal;

public final class PathUtils {

    private PathUtils() {}

    public static String lastName(String path) {
        if (path == null || path.isEmpty() || "/".equals(path)) return "/";
        String p = path.endsWith("/") ? path.substring(0, path.length() - 1) : path;
        int slash = p.lastIndexOf('/');
        return slash >= 0 ? p.substring(slash + 1) : p;
    }

    public static String normalize(String path) {
        if (path == null || path.trim().isEmpty()) return "/";
        String p = path.trim();
        while (p.contains("//")) p = p.replace("//", "/");
        while (p.length() > 1 && p.endsWith("/")) p = p.substring(0, p.length() - 1);
        return p;
    }

    public static String join(String parent, String child) {
        return "/".equals(parent) ? "/" + child : parent + "/" + child;
    }

    public static String parent(String path) {
        if (path == null || "/".equals(path)) return "/";
        int slash = path.lastIndexOf('/');
        return slash <= 0 ? "/" : path.substring(0, slash);
    }

    public static String extension(String filename) {
        if (filename == null) return "";
        int dot = filename.lastIndexOf('.');
        return (dot > 0 && dot < filename.length() - 1)
                ? filename.substring(dot + 1).toLowerCase() : "";
    }

    public static String htmlEscape(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
