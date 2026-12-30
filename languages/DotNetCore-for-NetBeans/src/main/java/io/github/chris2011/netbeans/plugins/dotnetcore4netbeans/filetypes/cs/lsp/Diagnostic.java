package io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.filetypes.cs.lsp;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONObject;

/** An error or a warning of the C# compiler. Lines and columns start at 0. */
record Diagnostic(boolean error, String code, String message, int line, int column, int endLine, int endColumn) {

    /** What the compiler says about code nobody needs: usings, unreachable code, variables, fields, events, local functions. */
    private static final Set<String> UNUSED = Set.of("CS8019", "IDE0005", "CS0162", "CS0168", "CS0219", "CS0169", "CS0414",
            "CS0649", "CS0067", "CS8321", "IDE0035", "IDE0051", "IDE0052", "IDE0059", "IDE0060");
    /** The compiler keeps them to itself during a build, the server passes them on as warnings. */
    private static final Set<String> HIDDEN = Set.of("CS8019", "CS8020", "CS8933");
    private static final int ERROR = 1;
    private static final int WARNING = 2;

    boolean unused() {
        return UNUSED.contains(code);
    }

    /** Belongs into the list of things to do. */
    boolean task() {
        return !HIDDEN.contains(code);
    }

    static List<Diagnostic> parse(JSONArray items) {
        return items.toList().stream().map(i -> parse(new JSONObject((Map<?, ?>) i)))
                .filter(Objects::nonNull).toList();
    }

    private static Diagnostic parse(JSONObject item) {
        int severity = item.optInt("severity", ERROR);
        if (severity > WARNING) {
            return null; // hints
        }
        JSONObject start = item.getJSONObject("range").getJSONObject("start");
        JSONObject end = item.getJSONObject("range").getJSONObject("end");
        return new Diagnostic(severity == ERROR, String.valueOf(item.opt("code")), item.optString("message"),
                start.getInt("line"), start.getInt("character"), end.getInt("line"), end.getInt("character"));
    }
}
