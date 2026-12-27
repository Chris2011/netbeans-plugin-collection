package io.github.chris2011.netbeans.plugins.common.nbjsonschema;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.text.BadLocationException;
import javax.swing.text.Document;

/**
 * Ermittelt den JSON-Pfad an einer bestimmten Cursor-Position im Dokument.
 * Unterstützt verschachtelte Objekte und Arrays.
 */
public class JsonPathResolver {

    private static final Logger LOG = Logger.getLogger(JsonPathResolver.class.getName());

    /**
     * Ermittelt den JSON-Pfad zur aktuellen Cursor-Position.
     * Beispiel: Bei {"a": {"b": "value|"}} würde ["a", "b"] zurückgegeben.
     */
    public static List<String> getPathAtOffset(Document doc, int offset) {
        List<String> path = new ArrayList<>();

        try {
            String text = doc.getText(0, doc.getLength());
            String beforeCursor = text.substring(0, offset);

            int braceDepth = 0;
            int bracketDepth = 0;
            String currentKey = null;
            StringBuilder keyBuilder = new StringBuilder();
            boolean inQuotes = false;
            boolean afterColon = false;
            char prevChar = 0;

            for (int i = beforeCursor.length() - 1; i >= 0; i--) {
                char c = beforeCursor.charAt(i);

                // Escape-Zeichen überspringen
                if (c == '\\' && i > 0) {
                    i--;
                    continue;
                }

                // Quote-Tracking
                if (c == '"' && prevChar != '\\') {
                    inQuotes = !inQuotes;

                    // Wenn wir gerade aus einem String kommen und vor einem Doppelpunkt waren
                    if (!inQuotes && afterColon && keyBuilder.length() > 0) {
                        currentKey = keyBuilder.reverse().toString();
                        keyBuilder.setLength(0);
                        afterColon = false;
                    }
                } else if (inQuotes) {
                    keyBuilder.append(c);
                } else {
                    // Außerhalb von Strings
                    if (c == '}') {
                        braceDepth++;
                    } else if (c == '{') {
                        braceDepth--;
                        if (braceDepth < 0 && currentKey != null) {
                            path.add(0, currentKey);
                            currentKey = null;
                        }
                    } else if (c == ']') {
                        bracketDepth++;
                    } else if (c == '[') {
                        bracketDepth--;
                    } else if (c == ':' && braceDepth == 0 && bracketDepth == 0) {
                        afterColon = true;
                    } else if (c == ',' && braceDepth == 0 && bracketDepth == 0) {
                        currentKey = null;
                        keyBuilder.setLength(0);
                    }
                }

                prevChar = c;
            }

            // Füge den letzten Key hinzu, falls vorhanden
            if (currentKey != null) {
                path.add(0, currentKey);
            }

        } catch (BadLocationException e) {
            e.printStackTrace();
        }

        return path;
    }

    /**
     * Navigiert durch ein JSON-Schema anhand eines Pfads.
     * @param schema Das Root-Schema
     * @param path Der Pfad als Liste von Keys
     * @return Das Schema-Node am Ende des Pfads, oder null
     */
    public static JsonNode navigateSchema(JsonNode schema, List<String> path) {
        JsonNode current = schema;

        for (String key : path) {
            if (current == null) {
                return null;
            }

            // Prüfe ob es ein "properties" Objekt gibt
            JsonNode properties = current.get("properties");
            if (properties != null && properties.has(key)) {
                current = properties.get(key);
            } else {
                // Fallback: direkter Zugriff
                current = current.get(key);
            }
        }

        return current;
    }

    /**
     * Extrahiert alle möglichen Property-Namen aus einem Schema-Node.
     */
    public static List<String> getPropertyNames(JsonNode schemaNode) {
        return getPropertyNames(schemaNode, schemaNode);
    }

    /**
     * Extrahiert alle möglichen Property-Namen aus einem Schema-Node.
     * @param schemaNode Der aktuelle Schema-Node
     * @param rootSchema Das Root-Schema für $ref Auflösung
     */
    public static List<String> getPropertyNames(JsonNode schemaNode, JsonNode rootSchema) {
        List<String> properties = new ArrayList<>();

        if (schemaNode == null) {
            LOG.log(Level.WARNING, "schemaNode is null!");
            return properties;
        }

        // Debug: Zeige die Top-Level Keys des Schema-Nodes
        LOG.log(Level.INFO, "Schema node keys: {0}", getFieldNames(schemaNode));

        // 1. Direkte properties
        JsonNode propsNode = schemaNode.get("properties");
        if (propsNode != null && propsNode.isObject()) {
            Iterator<String> fieldNames = propsNode.fieldNames();
            while (fieldNames.hasNext()) {
                String propName = fieldNames.next();
                if (!properties.contains(propName)) {
                    properties.add(propName);
                }
            }
            LOG.log(Level.INFO, "Found {0} direct properties", properties.size());
        }

        // 2. allOf - mehrere Schema-Fragmente zusammenführen
        JsonNode allOfNode = schemaNode.get("allOf");
        if (allOfNode != null && allOfNode.isArray()) {
            LOG.log(Level.INFO, "Found allOf with {0} items", allOfNode.size());
            for (JsonNode item : allOfNode) {
                // Rekursiv properties aus jedem allOf-Item extrahieren
                List<String> itemProps = getPropertyNames(item, rootSchema);
                for (String prop : itemProps) {
                    if (!properties.contains(prop)) {
                        properties.add(prop);
                    }
                }
            }
        }

        // 3. $ref - Referenzen auflösen
        JsonNode refNode = schemaNode.get("$ref");
        if (refNode != null && properties.isEmpty()) {
            String ref = refNode.asText();
            LOG.log(Level.INFO, "Found $ref: {0}", ref);

            // Versuche Referenz aufzulösen (nur lokale #/definitions/... Referenzen)
            if (ref.startsWith("#/definitions/")) {
                String defName = ref.substring("#/definitions/".length());
                if (rootSchema != null) {
                    JsonNode definitions = rootSchema.get("definitions");
                    if (definitions != null && definitions.has(defName)) {
                        JsonNode def = definitions.get(defName);
                        LOG.log(Level.INFO, "Resolved definition: {0}", defName);
                        List<String> refProps = getPropertyNames(def, rootSchema);
                        properties.addAll(refProps);
                    }
                }
            }
        }

        if (properties.isEmpty()) {
            LOG.log(Level.WARNING, "No properties found. Schema keys: {0}", getFieldNames(schemaNode));
        } else {
            LOG.log(Level.INFO, "Total properties found: {0}", properties.size());
        }

        return properties;
    }

    /**
     * Helper: Gibt alle Field-Namen eines JsonNode zurück.
     */
    private static List<String> getFieldNames(JsonNode node) {
        List<String> names = new ArrayList<>();
        if (node != null) {
            Iterator<String> fieldNames = node.fieldNames();
            while (fieldNames.hasNext()) {
                names.add(fieldNames.next());
            }
        }
        return names;
    }

    /**
     * Extrahiert alle möglichen Enum-Werte aus einem Schema-Node.
     */
    public static List<String> getEnumValues(JsonNode schemaNode) {
        List<String> values = new ArrayList<>();

        if (schemaNode == null) {
            return values;
        }

        JsonNode enumNode = schemaNode.get("enum");
        if (enumNode != null && enumNode.isArray()) {
            for (JsonNode value : enumNode) {
                values.add(value.asText());
            }
        }

        return values;
    }

    /**
     * Ermittelt die Beschreibung eines Schema-Nodes.
     */
    public static String getDescription(JsonNode schemaNode) {
        if (schemaNode == null) {
            return null;
        }

        JsonNode descNode = schemaNode.get("description");
        if (descNode != null) {
            return descNode.asText();
        }

        return null;
    }

    /**
     * Ermittelt den Typ eines Schema-Nodes.
     */
    public static String getType(JsonNode schemaNode) {
        if (schemaNode == null) {
            return null;
        }

        JsonNode typeNode = schemaNode.get("type");
        if (typeNode != null) {
            if (typeNode.isArray()) {
                // Mehrere mögliche Typen
                return typeNode.get(0).asText();
            } else {
                return typeNode.asText();
            }
        }

        return null;
    }
}
