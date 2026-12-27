package io.github.chris2011.netbeans.plugins.common.nbjsonschema;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.swing.text.BadLocationException;
import javax.swing.text.Document;

/**
 * Vereinfachte Darstellung der Cursor-Position im JSON-Dokument.
 */
public class JsonLocation {

    private final boolean inPropertyKey;
    private final boolean inEnumValue;
    private final String parentProperty;

    public JsonLocation(boolean inPropertyKey, boolean inEnumValue, String parentProperty) {
        this.inPropertyKey = inPropertyKey;
        this.inEnumValue = inEnumValue;
        this.parentProperty = parentProperty;
    }

    public boolean isInPropertyKey() {
        return inPropertyKey;
    }

    public boolean isInEnumValue() {
        return inEnumValue;
    }

    public String getParentProperty() {
        return parentProperty;
    }

    /**
     * Erzeugt JsonLocation aus dem gegebenen Document und Caret-Offset.
     */
    public static JsonLocation fromDocument(Document doc, int offset) {
        try {
            String text = doc.getText(0, doc.getLength());
            // Heuristik: prüfe ob Cursor in einem Property-Key oder Enum-Value

            // Context vor Cursor
            String before = text.substring(0, Math.max(0, offset));

            // Property-Key: Anführungszeichen gefolgt von Text und einem Doppelpunkt
            Pattern keyPattern = Pattern.compile("\\\"([^\\\"]*)$", Pattern.DOTALL);
            Matcher keyMatcher = keyPattern.matcher(before);
            boolean inKey = false;
            if (keyMatcher.find()) {
                String rest = before.substring(keyMatcher.end());
                inKey = rest.trim().startsWith(":");
            }

            // Enum-Value: einfacher Check auf String-Literal nach Doppelpunkt
            boolean inEnum = false;
            String parent = null;
            int lastColon = before.lastIndexOf(':');
            int lastBrace = before.lastIndexOf('{');
            if (lastColon > lastBrace) {
                // Suche letzten Property-Namen vor dem Doppelpunkt
                Pattern propPattern = Pattern.compile("\\\"([a-zA-Z0-9_\\-]+)\\\"\\s*:");
                Matcher propMatcher = propPattern.matcher(before.substring(0, lastColon));
                while (propMatcher.find()) {
                    parent = propMatcher.group(1);
                }
                // Quotes count to detect if inside a value
                long quoteCount = before.chars().filter(ch -> ch == '"').count();
                inEnum = (quoteCount % 2) == 1;
            }

            return new JsonLocation(inKey, inEnum, parent);
        } catch (BadLocationException ex) {
            return new JsonLocation(false, false, null);
        }
    }
}
