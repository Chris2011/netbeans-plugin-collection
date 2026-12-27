package io.github.chris2011.netbeans.plugins.common.nbjsonschema;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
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
 * Code-Completion für alle gängigen JSON-MIME-Typen.
 * Unterstützt verschachtelte Properties und intelligente Schema-Navigation.
 */
@MimeRegistrations({
    @MimeRegistration(mimeType = "application/json", service = CompletionProvider.class),
    @MimeRegistration(mimeType = "application/schema+json", service = CompletionProvider.class),
    @MimeRegistration(mimeType = "text/x-json", service = CompletionProvider.class),
    @MimeRegistration(mimeType = "text/package+x-json", service = CompletionProvider.class)
})
public class JsonSchemaCompletionProvider implements CompletionProvider {

    @Override
    public CompletionTask createTask(int queryType, JTextComponent component) {
        if (queryType != CompletionProvider.COMPLETION_QUERY_TYPE) {
            return null;
        }

        return new AsyncCompletionTask(new AsyncCompletionQuery() {
            @Override
            protected void query(CompletionResultSet resultSet, Document doc, int caretOffset) {
                new JsonSchemaCompletionQuery().query(resultSet, doc, caretOffset);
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
    private static class JsonSchemaCompletionQuery {

        private static final Logger LOG = Logger.getLogger(JsonSchemaCompletionQuery.class.getName());
        private final ObjectMapper mapper = new ObjectMapper();

        protected void query(CompletionResultSet resultSet, Document doc, int caretOffset) {
            try {
                LOG.log(Level.INFO, "=== JSON Schema Completion Query START ===");

                // Aktuelle Datei ermitteln - kann DataObject oder FileObject sein
                FileObject file = getFileObject(doc);
                if (file == null) {
                    LOG.log(Level.INFO, "No FileObject found");
                    return; // finish() wird im finally aufgerufen
                }

                LOG.log(Level.INFO, "File: {0}, MimeType: {1}", new Object[]{file.getNameExt(), file.getMIMEType()});

                // Schema für diese Datei ermitteln
                SchemaInfo info = SchemaManager.getDefault().getForFile(file).orElse(null);
                if (info == null) {
                    LOG.log(Level.INFO, "No schema found for: {0}", file.getNameExt());
                    return; // finish() wird im finally aufgerufen
                }

                LOG.log(Level.INFO, "Schema found: {0} from {1}", new Object[]{info.getName(), info.getUrl()});

                // Schema laden
                JsonNode schema = loadSchema(info);
                if (schema == null) {
                    LOG.log(Level.WARNING, "Failed to load schema");
                    return; // finish() wird im finally aufgerufen
                }

                LOG.log(Level.INFO, "Schema loaded successfully");

                // Dokument-Text für Analyse
                String docText = doc.getText(0, doc.getLength());
                LOG.log(Level.INFO, "Document length: {0}, caret: {1}", new Object[]{docText.length(), caretOffset});

                // Aktuellen Pfad im JSON ermitteln
                List<String> path = JsonPathResolver.getPathAtOffset(doc, caretOffset);
                LOG.log(Level.INFO, "Current path: {0}", path);

                // Zum entsprechenden Schema-Node navigieren
                JsonNode currentSchemaNode = JsonPathResolver.navigateSchema(schema, path);
                if (currentSchemaNode == null) {
                    currentSchemaNode = schema;
                }

                // IMMER Property-Namen anbieten wenn Schema vorhanden
                // Root-Schema für $ref Auflösung mitgeben
                List<String> properties = JsonPathResolver.getPropertyNames(currentSchemaNode, schema);
                LOG.log(Level.INFO, "Available properties: {0}", properties.size());

                if (!properties.isEmpty()) {
                    for (String prop : properties) {
                        String description = getPropertyDescription(currentSchemaNode, prop);
                        String insertText = "\"" + prop + "\": ";

                        resultSet.addItem(new JsonSchemaCompletionItem(insertText, description, caretOffset, 0));
                    }
                    LOG.log(Level.INFO, "Added {0} property suggestions", properties.size());
                } else {
                    LOG.log(Level.WARNING, "No properties found in schema!");
                }

                // Zusätzlich: Enum-Werte wenn in Value-Position
                if (isInValuePosition(doc, caretOffset)) {
                    List<String> enumValues = JsonPathResolver.getEnumValues(currentSchemaNode);
                    if (!enumValues.isEmpty()) {
                        for (String value : enumValues) {
                            String insertText = "\"" + value + "\"";
                            resultSet.addItem(
                                CompletionUtilities.newCompletionItemBuilder(insertText)
                                    .leftHtmlText(value)
                                    .build()
                            );
                        }
                        LOG.log(Level.INFO, "Added {0} enum value suggestions", enumValues.size());
                    }

                    // Auch boolean-Werte anbieten, falls Typ "boolean"
                    String type = JsonPathResolver.getType(currentSchemaNode);
                    if ("boolean".equals(type)) {
                        resultSet.addItem(
                            CompletionUtilities.newCompletionItemBuilder("true").build()
                        );
                        resultSet.addItem(
                            CompletionUtilities.newCompletionItemBuilder("false").build()
                        );
                        LOG.log(Level.INFO, "Added boolean suggestions");
                    }
                }

                LOG.log(Level.INFO, "=== JSON Schema Completion Query END ===");

            } catch (Exception e) {
                LOG.log(Level.SEVERE, "Exception in JSON Schema completion", e);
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
                return mapper.readTree(p.toFile());
            } catch (IOException ex) {
                ex.printStackTrace();
                return null;
            }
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

        /**
         * Prüft ob der Cursor in einer Value-Position ist (nach einem Doppelpunkt).
         */
        private boolean isInValuePosition(Document doc, int offset) {
            try {
                String text = doc.getText(0, offset);
                // Suche letzten Doppelpunkt vor dem Cursor
                int lastColon = text.lastIndexOf(':');
                int lastBrace = text.lastIndexOf('{');
                int lastComma = text.lastIndexOf(',');

                // Wenn Doppelpunkt nach letzter öffnender Klammer und nach letztem Komma
                return lastColon > lastBrace && lastColon > lastComma;
            } catch (Exception e) {
                return false;
            }
        }
    }
}
