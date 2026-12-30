package io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.notebook;

import java.util.TreeSet;
import org.json.JSONArray;
import org.json.JSONObject;

/** Writes JSON as Jupyter does, with sorted names and one space per level: only what changed is in a diff. */
final class JsonText {

    private JsonText() {
    }

    static String of(JSONObject json) {
        StringBuilder result = new StringBuilder();
        write(result, json, "\n");
        return result.append('\n').toString();
    }

    private static void write(StringBuilder result, Object value, String line) {
        String inner = line + ' ';
        String separator = inner;
        if (value instanceof JSONObject object) {
            result.append('{');
            for (String name : new TreeSet<>(object.keySet())) {
                quote(result.append(separator), name);
                write(result.append(": "), object.get(name), inner);
                separator = ',' + inner;
            }
            result.append(object.isEmpty() ? "" : line).append('}');
        } else if (value instanceof JSONArray array) {
            result.append('[');
            for (Object item : array) {
                write(result.append(separator), item, inner);
                separator = ',' + inner;
            }
            result.append(array.isEmpty() ? "" : line).append(']');
        } else if (value instanceof String text) {
            quote(result, text);
        } else {
            result.append(value); // numbers keep their digits, JSONObject.NULL is "null"
        }
    }

    private static void quote(StringBuilder result, String text) {
        result.append('"');
        for (char c : text.toCharArray()) {
            switch (c) {
                case '"', '\\' -> result.append('\\').append(c);
                case '\n' -> result.append("\\n");
                case '\r' -> result.append("\\r");
                case '\t' -> result.append("\\t");
                case '\b' -> result.append("\\b");
                case '\f' -> result.append("\\f");
                default -> result.append(c < ' ' ? String.format("\\u%04x", (int) c) : c);
            }
        }
        result.append('"');
    }
}
