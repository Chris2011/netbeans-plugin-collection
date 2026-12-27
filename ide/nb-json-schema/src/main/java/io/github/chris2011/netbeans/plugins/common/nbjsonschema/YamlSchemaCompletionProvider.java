package io.github.chris2011.netbeans.plugins.common.nbjsonschema;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import java.io.IOException;
import java.util.List;
import javax.swing.text.Document;
import javax.swing.text.JTextComponent;
import org.netbeans.api.editor.mimelookup.MimeRegistration;
import org.netbeans.api.editor.mimelookup.MimeRegistrations;
import org.netbeans.spi.editor.completion.CompletionProvider;
import org.netbeans.spi.editor.completion.CompletionResultSet;
import org.netbeans.spi.editor.completion.CompletionTask;
import org.netbeans.spi.editor.completion.support.AsyncCompletionQuery;
import org.netbeans.spi.editor.completion.support.AsyncCompletionTask;
import org.netbeans.spi.editor.completion.support.CompletionUtilities;
import org.openide.filesystems.FileObject;

/**
 * Code-Completion für YAML-Dateien basierend auf JSON-Schemas.
 * Funktioniert ähnlich wie JsonSchemaCompletionProvider, aber für YAML.
 */
@MimeRegistrations({
    @MimeRegistration(mimeType = "text/x-yaml", service = CompletionProvider.class),
    @MimeRegistration(mimeType = "application/x-yaml", service = CompletionProvider.class),
    @MimeRegistration(mimeType = "text/yaml", service = CompletionProvider.class)
})
public class YamlSchemaCompletionProvider implements CompletionProvider {

    @Override
    public CompletionTask createTask(int queryType, JTextComponent component) {
        if (queryType != CompletionProvider.COMPLETION_QUERY_TYPE) {
            return null;
        }

        return new AsyncCompletionTask(new AsyncCompletionQuery() {
            @Override
            protected void query(CompletionResultSet resultSet, Document doc, int caretOffset) {
                new YamlSchemaCompletionQuery().query(resultSet, doc, caretOffset);
            }
        }, component);
    }

    @Override
    public int getAutoQueryTypes(JTextComponent component, String typedText) {
        return 0;
    }

    /**
     * Interne Query-Klasse für die eigentliche Completion-Logik.
     */
    private static class YamlSchemaCompletionQuery {

        private final ObjectMapper jsonMapper = new ObjectMapper();
        private final ObjectMapper yamlMapper = new ObjectMapper(new YAMLFactory());

        protected void query(CompletionResultSet resultSet, Document doc, int caretOffset) {
        try {
            // Aktuelle Datei ermitteln - kann DataObject oder FileObject sein
            FileObject file = getFileObject(doc);
            if (file == null) {
                resultSet.finish();
                return;
            }

            // Schema für diese Datei ermitteln
            SchemaInfo info = SchemaManager.getDefault().getForFile(file).orElse(null);
            if (info == null) {
                resultSet.finish();
                return;
            }

            // Schema laden
            JsonNode schema = loadSchema(info);
            if (schema == null) {
                resultSet.finish();
                return;
            }

            // YAML-Pfad analysieren (vereinfacht)
            List<String> path = getYamlPathAtOffset(doc, caretOffset);

            // Zum entsprechenden Schema-Node navigieren
            JsonNode currentSchemaNode = JsonPathResolver.navigateSchema(schema, path);
            if (currentSchemaNode == null) {
                currentSchemaNode = schema;
            }

            // Vervollständige Property-Namen
            List<String> properties = JsonPathResolver.getPropertyNames(currentSchemaNode);
            for (String prop : properties) {
                String description = getPropertyDescription(currentSchemaNode, prop);
                String insertText = prop + ": ";

                resultSet.addItem(
                    CompletionUtilities.newCompletionItemBuilder(insertText)
                        .leftHtmlText(prop)
                        .rightHtmlText(description != null ? description : "")
                        .build()
                );
            }

            // Auch Enum-Werte anbieten
            List<String> enumValues = JsonPathResolver.getEnumValues(currentSchemaNode);
            for (String value : enumValues) {
                resultSet.addItem(
                    CompletionUtilities.newCompletionItemBuilder(value)
                        .leftHtmlText(value)
                        .build()
                );
            }

            } catch (Exception e) {
                e.printStackTrace();
            } finally {
                resultSet.finish();
            }
        }

        /**
         * Lädt und parst das JSON-Schema aus dem Cache oder Remote.
         */
        private JsonNode loadSchema(SchemaInfo info) {
        try {
            java.nio.file.Path p = SchemaManager.getDefault().fetch(info);
            return jsonMapper.readTree(p.toFile());
        } catch (IOException ex) {
            ex.printStackTrace();
            return null;
        }
    }

        /**
         * Ermittelt den YAML-Pfad an der Cursor-Position.
         * Vereinfachte Version - YAML-Hierarchie wird über Einrückung bestimmt.
         */
        private List<String> getYamlPathAtOffset(Document doc, int offset) {
        List<String> path = new java.util.ArrayList<>();

        try {
            String text = doc.getText(0, offset);
            String[] lines = text.split("\n");

            if (lines.length == 0) {
                return path;
            }

            // Letzte Zeile und deren Einrückung
            String currentLine = lines[lines.length - 1];
            int currentIndent = getIndentation(currentLine);

            // Rückwärts durch die Zeilen gehen und Hierarchie aufbauen
            for (int i = lines.length - 2; i >= 0; i--) {
                String line = lines[i].trim();
                if (line.isEmpty() || line.startsWith("#")) {
                    continue; // Überspringe leere Zeilen und Kommentare
                }

                int indent = getIndentation(lines[i]);

                if (indent < currentIndent) {
                    // Höhere Hierarchieebene gefunden
                    String key = extractYamlKey(line);
                    if (key != null) {
                        path.add(0, key);
                        currentIndent = indent;
                    }
                }
            }

        } catch (Exception e) {
            e.printStackTrace();
        }

        return path;
    }

        /**
         * Ermittelt die Einrückung einer Zeile (Anzahl führender Leerzeichen).
         */
        private int getIndentation(String line) {
        int count = 0;
        for (char c : line.toCharArray()) {
            if (c == ' ') {
                count++;
            } else if (c == '\t') {
                count += 2; // Tab = 2 Spaces
            } else {
                break;
            }
        }
        return count;
    }

        /**
         * Extrahiert den Key aus einer YAML-Zeile.
         * Beispiel: "  name: value" -> "name"
         */
        private String extractYamlKey(String line) {
        line = line.trim();
        int colonIndex = line.indexOf(':');
        if (colonIndex > 0) {
            return line.substring(0, colonIndex).trim();
        }
        return null;
    }

        /**
         * Ermittelt das FileObject aus dem Document.
         * Behandelt sowohl DataObject als auch FileObject.
         */
        private FileObject getFileObject(Document doc) {
            Object sdp = doc.getProperty(Document.StreamDescriptionProperty);
            if (sdp instanceof FileObject) {
                return (FileObject) sdp;
            } else if (sdp instanceof org.openide.loaders.DataObject) {
                return ((org.openide.loaders.DataObject) sdp).getPrimaryFile();
            }
            return null;
        }

        /**
         * Ermittelt die Beschreibung einer Property aus dem Schema.
         */
        private String getPropertyDescription(JsonNode schemaNode, String propertyName) {
            if (schemaNode == null) {
                return null;
            }

            JsonNode properties = schemaNode.get("properties");
            if (properties != null && properties.has(propertyName)) {
                JsonNode propNode = properties.get(propertyName);
                JsonNode descNode = propNode.get("description");
                if (descNode != null) {
                    return descNode.asText();
                }
            }

            return null;
        }
    }
}
