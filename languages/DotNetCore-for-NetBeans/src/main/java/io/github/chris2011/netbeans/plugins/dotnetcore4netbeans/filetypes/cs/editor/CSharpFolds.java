package io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.filetypes.cs.editor;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * Finds what can be folded in C# source: blocks, regions, comments and using directives of more than one line. The
 * language server csharp-ls does not offer folds.
 */
final class CSharpFolds {

    enum Kind {
        BLOCK, REGION, COMMENT, DOCUMENTATION, USINGS
    }

    /** @param title what the folded text shows, for a block or region */
    record Range(Kind kind, int start, int end, String title) {
    }

    private final String text;
    private final List<Range> result = new ArrayList<>();
    private final Deque<Integer> blocks = new ArrayDeque<>();
    private final Deque<Integer> regions = new ArrayDeque<>();
    private int pos;

    private CSharpFolds(String text) {
        this.text = text;
    }

    static List<Range> find(String text) {
        CSharpFolds folds = new CSharpFolds(text);
        while (folds.pos < text.length()) {
            folds.next();
        }
        folds.lines("//", "///", Kind.COMMENT);
        folds.lines("///", null, Kind.DOCUMENTATION);
        folds.lines("using ", null, Kind.USINGS);
        return folds.result;
    }

    private void next() {
        char c = text.charAt(pos);
        if (text.startsWith("//", pos)) {
            pos = lineEnd(pos);
        } else if (text.startsWith("/*", pos)) {
            int start = pos;
            pos = after("*/", pos + 2);
            add(Kind.COMMENT, start, pos, null);
        } else if (c == '"') {
            string();
        } else if (c == '\'') {
            pos = endOfLiteral('\'');
        } else if (c == '#' && firstOfLine(pos)) {
            directive();
        } else {
            if (c == '{') {
                blocks.push(pos);
            } else if (c == '}' && !blocks.isEmpty()) {
                int start = blockStart(blocks.pop());
                add(Kind.BLOCK, start, pos + 1, text.charAt(start) == '{' ? "{...}" : " {...}");
            }
            pos++;
        }
    }

    /** A brace on a line of its own folds up to the line above it, as in Visual Studio. */
    private int blockStart(int brace) {
        if (!firstOfLine(brace)) {
            return brace;
        }
        int start = brace;
        while (start > 0 && Character.isWhitespace(text.charAt(start - 1))) {
            start--;
        }
        return start == 0 ? brace : start;
    }

    private void string() {
        int quotes = 0;
        while (pos + quotes < text.length() && text.charAt(pos + quotes) == '"') {
            quotes++;
        }
        boolean verbatim = pos > 0 && (text.charAt(pos - 1) == '@' || pos > 1 && text.startsWith("@$", pos - 2));
        if (verbatim) {
            pos++;
            while (pos < text.length() && (text.charAt(pos) != '"' || text.startsWith("\"\"", pos))) {
                pos += text.charAt(pos) == '"' ? 2 : 1;
            }
            pos = Math.min(pos + 1, text.length());
        } else if (quotes >= 3) {
            pos = after("\"".repeat(quotes), pos + quotes); // raw string
        } else {
            pos = endOfLiteral('"');
        }
    }

    /** After the closing quote, or the end of the line when it is missing. */
    private int endOfLiteral(char quote) {
        int i = pos + 1;
        while (i < text.length() && text.charAt(i) != '\n') {
            char c = text.charAt(i);
            if (c == quote) {
                return i + 1;
            }
            i += c == '\\' ? 2 : 1;
        }
        return Math.min(i, text.length());
    }

    private void directive() {
        int end = lineEnd(pos);
        String line = text.substring(pos, end).strip();
        if (line.startsWith("#region")) {
            regions.push(pos);
        } else if (line.startsWith("#endregion") && !regions.isEmpty()) {
            int start = regions.pop();
            String title = text.substring(start + "#region".length(), lineEnd(start)).strip();
            add(Kind.REGION, start, end, title.isEmpty() ? "#region" : title);
        }
        pos = end;
    }

    /** Lines in a row that start with {@code prefix}, but not with {@code except}. */
    private void lines(String prefix, String except, Kind kind) {
        int start = -1;
        int end = -1;
        for (int line = 0; line <= text.length(); line = lineEnd(line) + 1) {
            int first = line;
            while (first < text.length() && (text.charAt(first) == ' ' || text.charAt(first) == '\t')) {
                first++;
            }
            boolean matches = text.startsWith(prefix, first) && (except == null || !text.startsWith(except, first))
                    && (kind != Kind.USINGS || text.substring(first, lineEnd(first)).strip().endsWith(";"))
                    && !insideFound(first);
            if (matches) {
                start = start < 0 ? first : start;
                end = lineEnd(first);
            } else if (start >= 0) {
                add(kind, start, end, null);
                start = -1;
            }
        }
        if (start >= 0) {
            add(kind, start, end, null);
        }
    }

    /** Not a line comment, but text in a block comment. */
    private boolean insideFound(int offset) {
        return result.stream().anyMatch(r -> r.kind == Kind.COMMENT && r.start < offset && offset < r.end);
    }

    private void add(Kind kind, int start, int end, String title) {
        int newLine = text.indexOf('\n', start);
        if (newLine >= 0 && newLine < end) {
            result.add(new Range(kind, start, end, title));
        }
    }

    private boolean firstOfLine(int offset) {
        return text.substring(text.lastIndexOf('\n', offset - 1) + 1, offset).isBlank();
    }

    private int lineEnd(int offset) {
        int end = text.indexOf('\n', offset);
        return end < 0 ? text.length() : end;
    }

    private int after(String end, int from) {
        int i = text.indexOf(end, from);
        return i < 0 ? text.length() : i + end.length();
    }
}
