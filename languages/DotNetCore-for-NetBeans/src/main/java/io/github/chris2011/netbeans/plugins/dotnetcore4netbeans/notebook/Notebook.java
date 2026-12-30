package io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.notebook;

import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.stream.Collectors;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** A Jupyter notebook (.ipynb, version 4). Whatever this plugin does not know stays as it is. Not safe for threads. */
final class Notebook {

    /** A piece of code or text. */
    static final class Cell {

        private final JSONObject json;

        private Cell(JSONObject json) {
            this.json = json;
        }

        Cell copy() {
            return new Cell(new JSONObject(json.toString()));
        }

        /** "code", "markdown" or "raw" */
        String type() {
            return json.optString("cell_type");
        }

        /** Only code has a number and outputs. */
        void setType(String type) {
            json.put("cell_type", type).remove("outputs");
            json.remove("execution_count");
            if (isCode()) {
                json.put("execution_count", JSONObject.NULL).put("outputs", new JSONArray());
            }
        }

        boolean isCode() {
            return "code".equals(type());
        }

        boolean isMarkdown() {
            return "markdown".equals(type());
        }

        String source() {
            return joined(json.opt("source"));
        }

        void setSource(String text) {
            json.put("source", lines(text));
        }

        /** Everything of another cell. */
        void take(Cell other) {
            if (other != this) {
                List.copyOf(json.keySet()).forEach(json::remove);
                other.json.keySet().forEach(name -> json.put(name, other.json.get(name)));
            }
        }

        /** @return 0 when it never ran */
        int count() {
            return json.optInt("execution_count");
        }

        String text() {
            return outputs().stream().map(Cell::text).filter(t -> !t.isEmpty()).collect(Collectors.joining("\n"));
        }

        private static String text(JSONObject output) {
            JSONObject data = output.optJSONObject("data");
            if (data != null) {
                return data.has("image/png") ? "" : joined(data.opt("text/plain"));
            }
            return "error".equals(output.optString("output_type"))
                    ? strip(output.has("traceback") && !output.getJSONArray("traceback").isEmpty()
                            ? output.getJSONArray("traceback").toList().stream().map(String::valueOf).collect(Collectors.joining("\n"))
                            : output.optString("ename") + ": " + output.optString("evalue"))
                    : joined(output.opt("text")).stripTrailing();
        }

        /** Without the colors of a terminal. */
        private static String strip(String text) {
            return text.replaceAll("\u001b\\[[\\d;]*m", "");
        }

        /** Whether the last expression had a value. */
        boolean hasResult() {
            return outputs().stream().anyMatch(o -> "execute_result".equals(o.optString("output_type")));
        }

        boolean failed() {
            return outputs().stream().anyMatch(o -> "error".equals(o.optString("output_type")));
        }

        /** PNG files. */
        List<byte[]> images() {
            return outputs().stream().map(o -> o.optJSONObject("data")).filter(d -> d != null && d.has("image/png"))
                    .map(d -> Base64.getMimeDecoder().decode(joined(d.get("image/png")))).toList();
        }

        private List<JSONObject> outputs() {
            List<JSONObject> result = new ArrayList<>();
            JSONArray found = json.optJSONArray("outputs");
            for (int i = 0; found != null && i < found.length(); i++) {
                result.add(found.getJSONObject(i));
            }
            return result;
        }

        /** @param result of the last expression, null for none; error likewise */
        void setOutputs(int count, String printed, String result, String error) {
            JSONArray outputs = new JSONArray();
            if (!printed.isEmpty()) {
                outputs.put(new JSONObject().put("output_type", "stream").put("name", "stdout").put("text", lines(printed)));
            }
            if (result != null) {
                outputs.put(new JSONObject().put("output_type", "execute_result").put("execution_count", count)
                        .put("metadata", new JSONObject()).put("data", new JSONObject().put("text/plain", lines(result))));
            }
            if (error != null) {
                outputs.put(new JSONObject().put("output_type", "error").put("ename", "Error")
                        .put("evalue", error.lines().findFirst().orElse("")).put("traceback", new JSONArray(error.lines().toList())));
            }
            json.put("execution_count", count).put("outputs", outputs);
        }
    }

    private final JSONObject json;
    private final List<Cell> cells = new ArrayList<>();

    private Notebook(JSONObject json) {
        this.json = json;
    }

    /** @throws JSONException when the text is no notebook */
    static Notebook parse(String text) {
        Notebook notebook = new Notebook(new JSONObject(text));
        JSONArray found = notebook.json.getJSONArray("cells");
        for (int i = 0; i < found.length(); i++) {
            notebook.cells.add(new Cell(found.getJSONObject(i)));
        }
        return notebook;
    }

    List<Cell> cells() {
        return cells;
    }

    /** @param source is copied, null for an empty cell with code */
    void insert(int index, Cell source) {
        Cell cell = source == null ? new Cell(new JSONObject().put("metadata", new JSONObject()).put("source", new JSONArray()))
                : source.copy();
        if (source == null) {
            cell.setType("code");
        }
        cell.json.remove("id");
        if (json.optInt("nbformat_minor") >= 5) { // from then on every cell has one of its own
            cell.json.put("id", UUID.randomUUID().toString().substring(0, 8));
        }
        cells.add(index, cell);
    }

    String toText() {
        return JsonText.of(json.put("cells", new JSONArray(cells.stream().map(c -> c.json).toList())));
    }

    /** Python and others have the same file type. A notebook that does not say its language counts as C#. */
    boolean isCSharp() {
        JSONObject metadata = json.optJSONObject("metadata");
        JSONObject kernel = metadata == null ? null : metadata.optJSONObject("kernelspec");
        JSONObject language = metadata == null ? null : metadata.optJSONObject("language_info");
        String name = kernel != null && kernel.has("language") ? kernel.getString("language")
                : language != null ? language.optString("name") : kernel != null ? kernel.optString("name") : "C#";
        return name.toLowerCase(Locale.ROOT).matches(".*(c#|csharp).*");
    }

    /** The format has texts as one string or as lines. */
    private static String joined(Object text) {
        return text instanceof JSONArray lines ? lines.toList().stream().map(String::valueOf).collect(Collectors.joining())
                : text instanceof String all ? all : "";
    }

    private static JSONArray lines(String text) {
        JSONArray result = new JSONArray();
        for (int start = 0; start < text.length();) {
            int end = text.indexOf('\n', start) + 1;
            result.put(text.substring(start, end == 0 ? text.length() : end));
            start = end == 0 ? text.length() : end;
        }
        return result;
    }
}
