package io.github.chris2011.netbeans.plugins.common.nbjsonschema;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.openide.filesystems.FileObject;

/**
 * Detektiert Schema-Deklarationen direkt in JSON/YAML-Dateien.
 *
 * Unterstützt:
 * - JSON: "$schema" Property im Root-Objekt
 * - YAML: "# yaml-language-server: $schema=..." Kommentar
 */
public class InlineSchemaDetector {

    private static final Logger LOG = Logger.getLogger(InlineSchemaDetector.class.getName());

    // Pattern für YAML-Schema-Kommentare
    // Beispiel: # yaml-language-server: $schema=https://example.com/schema.json
    private static final Pattern YAML_SCHEMA_PATTERN = Pattern.compile(
        "#\\s*yaml-language-server:\\s*\\$schema\\s*=\\s*([^\\s]+)",
        Pattern.CASE_INSENSITIVE
    );

    private static final ObjectMapper JSON_MAPPER = new ObjectMapper();
    private static final ObjectMapper YAML_MAPPER = new ObjectMapper(new YAMLFactory());

    /**
     * Extrahiert die Schema-URL aus einer JSON- oder YAML-Datei.
     *
     * @param file Die zu prüfende Datei
     * @return Optional mit der Schema-URL, falls gefunden
     */
    public static Optional<String> detectSchemaUrl(FileObject file) {
        if (file == null || !file.isValid()) {
            return Optional.empty();
        }

        String mimeType = file.getMIMEType();
        LOG.log(Level.FINE, "Detecting inline schema for {0} (MIME: {1})",
                new Object[]{file.getNameExt(), mimeType});

        // JSON-Dateien
        if (isJsonFile(mimeType, file.getExt())) {
            return detectJsonSchema(file);
        }

        // YAML-Dateien
        if (isYamlFile(mimeType, file.getExt())) {
            return detectYamlSchema(file);
        }

        return Optional.empty();
    }

    /**
     * Extrahiert die $schema-Property aus einer JSON-Datei.
     */
    private static Optional<String> detectJsonSchema(FileObject file) {
        try (InputStream is = file.getInputStream()) {
            JsonNode root = JSON_MAPPER.readTree(is);

            if (root != null && root.has("$schema")) {
                String schemaUrl = root.get("$schema").asText();
                if (schemaUrl != null && !schemaUrl.trim().isEmpty()) {
                    LOG.log(Level.INFO, "Found JSON $schema: {0}", schemaUrl);
                    return Optional.of(schemaUrl.trim());
                }
            }
        } catch (IOException e) {
            LOG.log(Level.FINE, "Could not parse JSON file for schema detection: {0}",
                    e.getMessage());
        }

        return Optional.empty();
    }

    /**
     * Extrahiert die Schema-URL aus einem YAML-Kommentar.
     * Sucht nach: # yaml-language-server: $schema=<URL>
     */
    private static Optional<String> detectYamlSchema(FileObject file) {
        try (InputStream is = file.getInputStream();
             BufferedReader reader = new BufferedReader(
                     new InputStreamReader(is, StandardCharsets.UTF_8))) {

            String line;
            int lineCount = 0;

            // Prüfe nur die ersten 10 Zeilen (YAML-Schema-Kommentare sind typischerweise am Anfang)
            while ((line = reader.readLine()) != null && lineCount < 10) {
                lineCount++;

                Matcher matcher = YAML_SCHEMA_PATTERN.matcher(line);
                if (matcher.find()) {
                    String schemaUrl = matcher.group(1);
                    if (schemaUrl != null && !schemaUrl.trim().isEmpty()) {
                        LOG.log(Level.INFO, "Found YAML schema comment: {0}", schemaUrl);
                        return Optional.of(schemaUrl.trim());
                    }
                }

                // Alternativ: Prüfe ob YAML auch $schema als Property hat (weniger üblich)
                if (line.trim().startsWith("$schema:")) {
                    String schemaUrl = line.substring(line.indexOf(':') + 1).trim();
                    // Entferne Anführungszeichen falls vorhanden
                    schemaUrl = schemaUrl.replaceAll("^['\"]|['\"]$", "");
                    if (!schemaUrl.isEmpty()) {
                        LOG.log(Level.INFO, "Found YAML $schema property: {0}", schemaUrl);
                        return Optional.of(schemaUrl);
                    }
                }
            }
        } catch (IOException e) {
            LOG.log(Level.FINE, "Could not read YAML file for schema detection: {0}",
                    e.getMessage());
        }

        return Optional.empty();
    }

    /**
     * Prüft ob es sich um eine JSON-Datei handelt.
     */
    private static boolean isJsonFile(String mimeType, String extension) {
        if (mimeType != null) {
            if (mimeType.equals("application/json")
                || mimeType.equals("text/x-json")
                || mimeType.startsWith("application/") && mimeType.endsWith("+json")) {
                return true;
            }
        }

        return extension != null && (extension.equalsIgnoreCase("json")
                || extension.equalsIgnoreCase("jsonc"));
    }

    /**
     * Prüft ob es sich um eine YAML-Datei handelt.
     */
    private static boolean isYamlFile(String mimeType, String extension) {
        if (mimeType != null) {
            if (mimeType.equals("text/x-yaml")
                || mimeType.equals("application/x-yaml")
                || mimeType.equals("text/yaml")
                || mimeType.startsWith("application/") && mimeType.endsWith("+yaml")) {
                return true;
            }
        }

        return extension != null && (extension.equalsIgnoreCase("yml")
                || extension.equalsIgnoreCase("yaml"));
    }
}
