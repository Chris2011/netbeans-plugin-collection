package io.github.chris2011.netbeans.plugins.common.nbjsonschema;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

/**
 * Client für die Integration mit schemastore.org.
 * Lädt den Schema-Katalog und einzelne Schemas herunter und cached sie lokal.
 */
public class SchemaStoreClient {

    private static final String CATALOG_URL = "https://www.schemastore.org/api/json/catalog.json";
    private static final long CACHE_VALIDITY_HOURS = 24;

    private final Path cacheDir;
    private final ObjectMapper mapper = new ObjectMapper();
    private Map<String, SchemaInfo> catalogCache = new HashMap<>();
    private Instant lastCatalogUpdate = null;

    public SchemaStoreClient(Path cacheDir) {
        this.cacheDir = cacheDir;
        try {
            Files.createDirectories(cacheDir);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    /**
     * Lädt den Katalog von schemastore.org und aktualisiert den lokalen Cache.
     */
    public synchronized List<SchemaInfo> loadCatalog() throws IOException {
        // Prüfe ob Cache noch gültig ist
        if (lastCatalogUpdate != null && catalogCache != null && !catalogCache.isEmpty()) {
            long hoursSinceUpdate = TimeUnit.MILLISECONDS.toHours(
                Instant.now().toEpochMilli() - lastCatalogUpdate.toEpochMilli()
            );
            if (hoursSinceUpdate < CACHE_VALIDITY_HOURS) {
                return new ArrayList<>(catalogCache.values());
            }
        }

        // Lade Katalog von schemastore.org
        Path catalogFile = cacheDir.resolve("catalog.json");
        downloadFile(CATALOG_URL, catalogFile);

        // Parse Katalog
        JsonNode root = mapper.readTree(catalogFile.toFile());
        JsonNode schemas = root.get("schemas");

        catalogCache.clear();
        if (schemas != null && schemas.isArray()) {
            for (JsonNode schema : schemas) {
                String name = schema.has("name") ? schema.get("name").asText() : null;
                String url = schema.has("url") ? schema.get("url").asText() : null;
                String description = schema.has("description") ? schema.get("description").asText() : "";

                if (name != null && url != null) {
                    // Generiere Dateinamen aus URL
                    String filename = generateFilename(url);
                    SchemaInfo info = new SchemaInfo(name, url, filename);
                    info.setDescription(description);

                    // Extrahiere fileMatch patterns
                    if (schema.has("fileMatch")) {
                        JsonNode fileMatch = schema.get("fileMatch");
                        List<String> patterns = new ArrayList<>();
                        if (fileMatch.isArray()) {
                            for (JsonNode pattern : fileMatch) {
                                patterns.add(pattern.asText());
                            }
                        }
                        info.setFileMatchPatterns(patterns);
                    }

                    catalogCache.put(name, info);
                }
            }
        }

        lastCatalogUpdate = Instant.now();
        return new ArrayList<>(catalogCache.values());
    }

    /**
     * Sucht ein Schema im Katalog anhand des Namens.
     */
    public Optional<SchemaInfo> findByName(String name) {
        try {
            if (catalogCache.isEmpty()) {
                loadCatalog();
            }
            return Optional.ofNullable(catalogCache.get(name));
        } catch (IOException e) {
            return Optional.empty();
        }
    }

    /**
     * Sucht ein Schema im Katalog anhand der URL.
     */
    public Optional<SchemaInfo> findByUrl(String url) {
        try {
            if (catalogCache.isEmpty()) {
                loadCatalog();
            }
            return catalogCache.values().stream()
                .filter(info -> info.getUrl().equals(url))
                .findFirst();
        } catch (IOException e) {
            return Optional.empty();
        }
    }

    /**
     * Lädt ein Schema herunter und speichert es im Cache.
     * Unterstützt sowohl URLs als auch lokale Dateipfade.
     */
    public Path fetchSchema(SchemaInfo info) throws IOException {
        String url = info.getUrl();

        // Prüfe ob es ein lokaler Pfad ist
        if (isLocalPath(url)) {
            Path localPath = Path.of(url);
            if (Files.exists(localPath)) {
                return localPath;
            }
            throw new IOException("Local schema file not found: " + url);
        }

        // Remote URL - laden und cachen
        Path schemaFile = cacheDir.resolve(info.getFilename());

        // Wenn Datei bereits existiert und jünger als CACHE_VALIDITY_HOURS ist, verwende Cache
        if (Files.exists(schemaFile)) {
            long fileAge = TimeUnit.MILLISECONDS.toHours(
                Instant.now().toEpochMilli() - Files.getLastModifiedTime(schemaFile).toMillis()
            );
            if (fileAge < CACHE_VALIDITY_HOURS) {
                return schemaFile;
            }
        }

        // Ansonsten: herunterladen
        downloadFile(info.getUrl(), schemaFile);
        return schemaFile;
    }

    /**
     * Prüft ob es sich um einen lokalen Dateipfad handelt.
     */
    private boolean isLocalPath(String path) {
        // Absolute Pfade (Windows und Unix)
        if (path.matches("^[A-Za-z]:[/\\\\].*") || path.startsWith("/") || path.startsWith("\\\\")) {
            return true;
        }

        // Relative Pfade (beginnen nicht mit http/https/ftp)
        if (!path.startsWith("http://") && !path.startsWith("https://") && !path.startsWith("ftp://")) {
            return true;
        }

        return false;
    }

    /**
     * Lädt eine URL herunter und speichert sie in einer Datei.
     */
    private void downloadFile(String urlString, Path target) throws IOException {
        URL url = new URL(urlString);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestProperty("User-Agent", "NetBeans-JSON-Schema-Plugin/1.0");
        conn.setConnectTimeout(10000);
        conn.setReadTimeout(30000);

        try (InputStream in = conn.getInputStream()) {
            Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            conn.disconnect();
        }
    }

    /**
     * Generiert einen Dateinamen aus einer Schema-URL.
     */
    private String generateFilename(String url) {
        // Extrahiere den letzten Teil der URL
        String[] parts = url.split("/");
        String filename = parts[parts.length - 1];

        // Stelle sicher, dass es eine .json Endung hat
        if (!filename.endsWith(".json")) {
            filename += ".json";
        }

        // Ersetze ungültige Zeichen
        filename = filename.replaceAll("[^a-zA-Z0-9._-]", "_");

        return filename;
    }

    /**
     * Löscht den gesamten Schema-Cache.
     */
    public void clearCache() throws IOException {
        Files.walk(cacheDir)
            .filter(Files::isRegularFile)
            .forEach(path -> {
                try {
                    Files.delete(path);
                } catch (IOException e) {
                    e.printStackTrace();
                }
            });
        catalogCache.clear();
        lastCatalogUpdate = null;
    }
}
