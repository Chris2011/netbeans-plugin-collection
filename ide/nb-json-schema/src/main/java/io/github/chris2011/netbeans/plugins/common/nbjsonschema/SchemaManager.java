package io.github.chris2011.netbeans.plugins.common.nbjsonschema;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.prefs.Preferences;
import org.openide.filesystems.FileObject;
import org.openide.util.NbPreferences;

/**
 * Verwaltet verfügbare JSON-Schemas: Liste, Download, Cache und Zuordnung zu
 * Dateien. Integriert automatisches Schema-Matching basierend auf Dateinamen.
 */
public class SchemaManager {

    private static final Logger LOG = Logger.getLogger(SchemaManager.class.getName());

    // Verzeichnis für lokale Caches
    private static final Path CACHE_DIR = Paths.get(
        NbPreferences.forModule(SchemaManager.class).get("cacheDir",
            System.getProperty("user.home") + "/.netbeans/jsonschema")
    );

    // Preferences für Zuordnung Dateipfad -> Schema-URL
    private final Preferences prefs = NbPreferences.forModule(SchemaManager.class);

    private static SchemaManager instance;
    private SchemaStoreClient schemaStoreClient;

    public static synchronized SchemaManager getDefault() {
        if (instance == null) {
            instance = new SchemaManager();
        }
        return instance;
    }

    private SchemaManager() {
        try {
            Files.createDirectories(CACHE_DIR);
            schemaStoreClient = new SchemaStoreClient(CACHE_DIR);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    /**
     * Liste aller verfügbaren Schemas aus schemastore.org.
     */
    public List<SchemaInfo> listAvailable() {
        try {
            return schemaStoreClient.loadCatalog();
        } catch (IOException e) {
            e.printStackTrace();
            return Collections.emptyList();
        }
    }

    /**
     * Lädt ein Schema herunter und cached es lokal.
     */
    public Path fetch(SchemaInfo info) throws IOException {
        return schemaStoreClient.fetchSchema(info);
    }

    /**
     * Ermittelt das aktuell zugeordnete Schema für eine Datei.
     * Priorisierung:
     * 0. Inline-Deklaration in der Datei ($schema in JSON, yaml-language-server in YAML)
     * 1. Manuelle Zuordnung (Preferences)
     * 2. Automatisches Mapping über FilenameMatcher
     * 3. Pattern-Matching aus schemastore.org Katalog
     */
    public Optional<SchemaInfo> getForFile(FileObject file) {
        if (file == null) {
            LOG.log(Level.INFO, "File is null");
            return Optional.empty();
        }

        String filename = file.getNameExt();
        LOG.log(Level.INFO, "Looking for schema for: {0}", filename);

        // 0. Prüfe Inline-Schema-Deklaration in der Datei
        Optional<String> inlineSchemaUrl = InlineSchemaDetector.detectSchemaUrl(file);
        if (inlineSchemaUrl.isPresent()) {
            String schemaUrl = inlineSchemaUrl.get();
            LOG.log(Level.INFO, "Inline schema declaration found: {0}", schemaUrl);

            // Relative Pfade relativ zur Datei auflösen
            schemaUrl = resolveSchemaPath(file, schemaUrl);
            LOG.log(Level.FINE, "Resolved schema path: {0}", schemaUrl);

            String finalSchemaUrl = schemaUrl;
            Optional<SchemaInfo> result = schemaStoreClient.findByUrl(finalSchemaUrl)
                .or(() -> createSchemaInfoFromUrl(finalSchemaUrl));
            if (result.isPresent()) {
                LOG.log(Level.INFO, "Schema resolved from inline declaration: {0}", result.get().getName());
            }
            return result;
        }

        // 1. Prüfe manuelle Zuordnung
        String key = file.getPath();
        String manualSchemaUrl = prefs.get(key, null);
        if (manualSchemaUrl != null) {
            LOG.log(Level.INFO, "Manual schema URL: {0}", manualSchemaUrl);
            return schemaStoreClient.findByUrl(manualSchemaUrl);
        }

        // 2. Automatisches Mapping über FilenameMatcher
        String relativePath = getRelativePath(file);
        LOG.log(Level.FINE, "Relative path: {0}", relativePath);

        Optional<String> schemaUrl = FilenameMatcher.getSchemaUrl(filename, relativePath);
        if (schemaUrl.isPresent()) {
            LOG.log(Level.INFO, "FilenameMatcher found URL: {0}", schemaUrl.get());
            Optional<SchemaInfo> result = schemaStoreClient.findByUrl(schemaUrl.get())
                .or(() -> createSchemaInfoFromUrl(schemaUrl.get()));
            if (result.isPresent()) {
                LOG.log(Level.INFO, "Schema resolved: {0}", result.get().getName());
            }
            return result;
        }

        LOG.log(Level.FINE, "No FilenameMatcher match, trying catalog patterns...");

        // 3. Pattern-Matching aus schemastore.org Katalog
        try {
            List<SchemaInfo> allSchemas = schemaStoreClient.loadCatalog();
            LOG.log(Level.FINE, "Catalog loaded: {0} schemas", allSchemas.size());
            for (SchemaInfo info : allSchemas) {
                if (matchesFilePattern(filename, relativePath, info)) {
                    LOG.log(Level.INFO, "Catalog pattern match: {0}", info.getName());
                    return Optional.of(info);
                }
            }
        } catch (IOException e) {
            LOG.log(Level.SEVERE, "Error loading catalog", e);
        }

        LOG.log(Level.INFO, "No schema found for: {0}", filename);
        return Optional.empty();
    }

    /**
     * Speichert die manuelle Zuordnung einer Datei zu einem Schema.
     */
    public void setForFile(FileObject file, SchemaInfo info) {
        String key = file.getPath();
        prefs.put(key, info.getUrl());
    }

    /**
     * Entfernt die manuelle Zuordnung für eine Datei.
     */
    public void clearForFile(FileObject file) {
        String key = file.getPath();
        prefs.remove(key);
    }

    /**
     * Löscht den gesamten Schema-Cache.
     */
    public void clearCache() throws IOException {
        schemaStoreClient.clearCache();
    }

    /**
     * Ermittelt den relativen Pfad einer Datei im Projekt.
     */
    private String getRelativePath(FileObject file) {
        // Versuche Projekt-Root zu finden
        FileObject projectRoot = findProjectRoot(file);
        if (projectRoot != null) {
            return org.openide.filesystems.FileUtil.getRelativePath(projectRoot, file);
        }
        return file.getPath();
    }

    /**
     * Sucht das Projekt-Root-Verzeichnis für eine Datei.
     */
    private FileObject findProjectRoot(FileObject file) {
        FileObject current = file.getParent();
        while (current != null) {
            // Prüfe auf typische Projekt-Marker
            if (current.getFileObject("pom.xml") != null
                || current.getFileObject("build.gradle") != null
                || current.getFileObject("package.json") != null
                || current.getFileObject(".git") != null) {
                return current;
            }
            current = current.getParent();
        }
        return null;
    }

    /**
     * Prüft ob eine Datei zu den fileMatch-Patterns eines Schemas passt.
     */
    private boolean matchesFilePattern(String filename, String relativePath, SchemaInfo info) {
        List<String> patterns = info.getFileMatchPatterns();
        if (patterns == null || patterns.isEmpty()) {
            return false;
        }

        String normalizedPath = relativePath.replace('\\', '/');

        for (String pattern : patterns) {
            // Einfaches Glob-Pattern Matching
            if (matchesGlobPattern(filename, pattern) || matchesGlobPattern(normalizedPath, pattern)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Einfaches Glob-Pattern Matching.
     */
    private boolean matchesGlobPattern(String text, String pattern) {
        // Konvertiere Glob-Pattern zu RegEx
        String regex = pattern
            .replace(".", "\\.")
            .replace("*", ".*")
            .replace("?", ".");

        return text.matches(regex);
    }

    /**
     * Löst relative Schema-Pfade relativ zur aktuellen Datei auf.
     */
    private String resolveSchemaPath(FileObject file, String schemaPath) {
        // Wenn es eine URL ist (http/https), nicht auflösen
        if (schemaPath.startsWith("http://") || schemaPath.startsWith("https://")) {
            return schemaPath;
        }

        // Wenn es ein absoluter Pfad ist, nicht auflösen
        if (schemaPath.matches("^[A-Za-z]:[/\\\\].*") || schemaPath.startsWith("/") || schemaPath.startsWith("\\\\")) {
            return schemaPath;
        }

        // Relativer Pfad - relativ zur Datei auflösen
        try {
            FileObject parent = file.getParent();
            if (parent != null) {
                // Konvertiere zu java.nio.Path für einfachere Pfad-Manipulation
                String parentPath = parent.getPath();
                Path resolvedPath = Paths.get(parentPath).resolve(schemaPath).normalize();
                return resolvedPath.toString();
            }
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Could not resolve relative schema path: {0}", schemaPath);
        }

        return schemaPath;
    }

    /**
     * Erstellt ein SchemaInfo-Objekt aus einer URL (Fallback).
     */
    private Optional<SchemaInfo> createSchemaInfoFromUrl(String url) {
        String[] parts = url.split("[/\\\\]");
        String filename = parts[parts.length - 1];
        String name = filename.replace(".json", "").replace(".yaml", "").replace(".yml", "");

        SchemaInfo info = new SchemaInfo(name, url, filename);
        return Optional.of(info);
    }
}
