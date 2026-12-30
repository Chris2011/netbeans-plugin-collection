package io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.filetypes.cs.lsp;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Private methods, properties and fields nobody uses: the compiler only reports fields, and those not while typing.
 * shortcut: only sees members that say "private" and types in one file, the server's references would know the rest.
 */
final class UnusedMembers {

    /** Comments, strings and characters; the holes of an interpolated string count as text, see {@link #find}. */
    private static final Pattern TEXT = Pattern.compile("//[^\\n]*|/\\*.*?\\*/|@\"(?:[^\"]|\"\")*\"|\"\"\".*?\"\"\"|"
            + "\"(?:[^\"\\\\\\n]|\\\\.)*\"|'(?:[^'\\\\\\n]|\\\\.)+'", Pattern.DOTALL);
    private static final Pattern MEMBER = Pattern.compile("\\bprivate\\s+(?!protected\\b)(?:(?:static|async|unsafe|readonly|new)\\s+)*"
            + "[\\w.<>,?\\[\\] ]+?\\s+(\\w+)\\s*(?:<[\\w, ]+>\\s*)?(?=[({;=])");
    private static final Pattern WORD = Pattern.compile("\\w+");

    private UnusedMembers() {
    }

    /** @return start and end of each name */
    static List<int[]> find(String source) {
        List<int[]> result = new ArrayList<>();
        if (source.contains("partial ")) {
            return result; // the caller can be in another file
        }
        Map<String, Integer> words = new HashMap<>();
        Matcher word = WORD.matcher(TEXT.matcher(source).replaceAll(m -> m.group().startsWith("\"")
                && source.charAt(Math.max(0, m.start() - 1)) == '$' ? Matcher.quoteReplacement(m.group()) : " "));
        while (word.find()) {
            words.merge(word.group(), 1, Integer::sum);
        }
        String code = TEXT.matcher(source).replaceAll(m -> " ".repeat(m.end() - m.start()));
        for (Matcher member = MEMBER.matcher(code); member.find();) {
            if (words.getOrDefault(member.group(1), 0) == 1) {
                result.add(new int[]{member.start(1), member.end(1)});
            }
        }
        return result;
    }
}
