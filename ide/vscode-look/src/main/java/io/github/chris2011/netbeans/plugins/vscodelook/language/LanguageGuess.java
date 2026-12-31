package io.github.chris2011.netbeans.plugins.vscodelook.language;

import io.github.chris2011.netbeans.common.language.LanguageMode;
import java.io.IOException;
import java.io.Writer;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.json.simple.parser.JSONParser;
import org.json.simple.parser.ParseException;
import org.openide.filesystems.FileObject;
import org.openide.filesystems.FileUtil;

/**
 * The language of a text without a file name (SPEC.md 2zu). NetBeans knows types by the name of a file, so this finds the
 * name such a text would have, and NetBeans says the type of that. Rather none than a wrong one: it is looked for again after
 * the next change, but once found it stays.
 */
public final class LanguageGuess {

    private static final Logger LOG = Logger.getLogger(LanguageGuess.class.getName());
    /** Points a language needs. */
    private static final int ENOUGH = 3;
    /** The beginning tells enough. */
    private static final int MAX = 20_000;
    private static final Pattern SCRIPT = Pattern.compile("#!.*\\b(bash|sh|zsh|python|node|ruby|perl|php|pwsh)[\\d.]*\\b.*");
    private static final Pattern TAG = Pattern.compile("<([A-Za-z][\\w:.-]*)[^<]*>[\\s\\S]*");
    private static final Pattern HTML = Pattern.compile("(?i)html|head|body|div|span|p|a|ul|ol|li|table|form|section|main|nav|header"
            + "|footer|article|h[1-6]|script|style|button|input|img");
    private static final String ACCESS = "^\\s*(?:public|private|protected)\\s+(?:(?:static|final|abstract|sealed|async|override|readonly)\\s+)*";

    /** A sign of a language: what it is worth; it counts twice at most. */
    private record Sign(int points, Pattern pattern) {
    }

    private record Language(String file, List<Sign> signs) {
    }

    /** With as many points the first one wins. */
    private static final List<Language> LANGUAGES = List.of(
            language("x.java", 2, "^\\s*package [\\w.]+;", 2, "^\\s*import (static )?[\\w.]+(\\.\\*)?;", 3, "\\bvoid main\\(String",
                    2, ACCESS + "(class|interface|enum|record|void|int|long|boolean|double|String|[A-Z]\\w*(<[^>\\n]*>)?)\\s+\\w+",
                    3, "\\bSystem\\.(out|err)\\.print", 2, "^\\s*@(Override|Test|Autowired|Entity|Deprecated)\\b", 2, "\\bthrows [A-Z]",
                    1, "\\bnew [A-Z]\\w*(<[^>\\n]*>)?\\("),
            language("x.cs", 3, "^\\s*using (static )?[A-Z][\\w.]*;", 2, "^\\s*namespace [\\w.]+", 3, "\\{ get; ", 3, "\\bConsole\\.(Write|Read)",
                    2, ACCESS + "(class|interface|enum|record|struct|void|int|long|bool|double|string|[A-Z]\\w*(<[^>\\n]*>)?)\\s+\\w+"),
            language("x.php", 6, "<\\?php\\b"),
            language("x.js", 1, "\\b(const|let|var) [\\w{\\[][^=\\n]* = ", 1, "=> ?[{(\\w]", 2, "\\bfunction\\b ?\\w*\\([^)\\n]*\\) ?\\{",
                    2, "\\bconsole\\.(log|error|warn)\\(", 2, "\\brequire\\(['\"]", 3, "^\\s*import [^;\\n]* from ['\"]",
                    2, "^\\s*export (default|const|function|class|async)\\b", 1, "[!=]==", 1, "\\b(document|window)\\.", 3, "\\bmodule\\.exports\\b"),
            language("x.ts", 1, "\\b(const|let|var) [\\w{\\[][^=\\n]* = ", 1, "=> ?[{(\\w]", 2, "\\bfunction\\b ?\\w*\\([^)\\n]*\\)[^{\\n]*\\{",
                    2, "\\bconsole\\.(log|error|warn)\\(", 3, "^\\s*import [^;\\n]* from ['\"]",
                    2, "^\\s*export (default|const|function|class|async|interface|type|enum)\\b", 1, "[!=]==", 1, "\\b(document|window)\\.",
                    3, "[\\w?)]: ?(string|number|boolean|any|void|unknown|never)\\b", 3, "^\\s*(export )?(interface \\w+[^{\\n]*\\{|type \\w+(<[^>\\n]*>)? = )",
                    3, "^\\s*import type\\b"),
            language("x.py", 3, "^\\s*(async )?def \\w+\\(.*:\\s*$", 3, "^\\s*class \\w+(\\(.*\\))?:\\s*$", 3, "^from [\\w.]+ import ",
                    2, "^import [\\w.]+( as \\w+)?(, [\\w.]+)*\\s*$", 1, "^\\s*(if|for|while|elif|else|try|except|with)\\b.*:\\s*$", 1, "\\bself\\.",
                    1, "^\\s*print\\(", 3, "\\b__name__\\b"),
            language("x.go", 2, "^package \\w+\\s*$", 3, "^func (\\([^)\\n]*\\) )?\\w+\\([^\\n]*\\{\\s*$", 1, " := ", 2, "^import (\\(|\")", 2, "\\bfmt\\.[A-Z]"),
            language("x.rs", 2, "\\bfn \\w+(<[^>\\n]*>)?\\([^\\n]*\\{\\s*$", 3, "\\blet mut ", 2, "^\\s*(pub )?(struct|enum|trait|impl|mod)\\b[^\\n]*\\{",
                    3, "\\b(println|format|vec|panic)!", 3, "^\\s*use [\\w]+::", 2, "&(mut |str\\b|self\\b)"),
            language("x.cpp", 3, "^\\s*#include <\\w+>", 3, "\\bstd::", 3, "\\busing namespace ", 2, "\\btemplate ?<", 2, "^\\s*#(include|define|ifndef|pragma) "),
            language("x.c", 3, "^\\s*#include [<\"][\\w/]+\\.h[>\"]", 2, "^\\s*#(define|ifndef|ifdef) ", 1, "\\bint main\\(", 1, "\\bprintf\\(", 1, "\\b(struct|typedef) "),
            language("x.kt", 3, "\\bfun (\\w+\\.)?\\w+\\(", 1, "\\bval \\w+", 3, "\\bdata class ", 1, "\\bvar \\w+:"),
            language("x.rb", 2, "^\\s*def [\\w.]+[?!]?(\\([^:\\n]*\\))?\\s*$", 1, "^\\s*end\\s*$", 2, "^\\s*puts ", 2, "^\\s*require(_relative)? ['\"]",
                    3, "\\bdo \\|[^|\\n]*\\|", 3, "^\\s*attr_(accessor|reader|writer) "),
            language("x.lua", 2, "\\blocal (function )?\\w+", 2, "\\bthen\\s*$", 1, "^\\s*end\\s*$"),
            language("x.ps1", 3, "\\b(Get|Set|New|Remove|Write|Import|Invoke|Add|Start|Stop|Where|ForEach|Select|Test|Out|Join)-[A-Z]\\w+",
                    1, "^\\s*\\$\\w+ = ", 2, "^\\s*(?i:param) ?\\(", 1, " -(eq|ne|like|match|gt|lt) "),
            language("x.sh", 3, "^\\s*(if|while) \\[\\[? .* \\]\\]?", 2, "^\\s*(fi|done|esac)\\b", 1, "^\\s*(echo|export|sudo|cd|mkdir|curl|apt-get|chmod|rm|cp) ",
                    1, "\\$(\\{\\w+|\\(|\\w+)"),
            language("x.sql", 3, "(?i)^\\s*(insert into|delete from|alter table|drop table|create (or replace )?(table|view|index|database|unique index)) \\S",
                    3, "(?i)^\\s*select\\s+(\\*|[\\w.\"`]+(\\s+as\\s+\\w+)?\\s*,)[\\s\\S]*?\\sfrom\\s+\\S", 2, "(?i)^\\s*select\\s[\\s\\S]*?\\sfrom\\s+\\S",
                    1, "(?i)^\\s*(where|(left |right |inner )?join|order by|group by)\\s", 2, "(?i)^\\s*update \\S+\\s+set\\s"),
            language("x.scss", 1, "^\\s*[.#@:&\\w][^;{}()\\n]*\\{\\s*$", 1, "^\\s*[a-z-]+:\\s*[^;{}\\n]+;\\s*$", 3, "^\\s*\\$[\\w-]+:\\s", 3, "^\\s*@(mixin|include|use) ",
                    2, "^\\s*&[:.-]"),
            language("x.css", 1, "^\\s*[.#@:*\\w][^;{}()=\\n]*\\{\\s*$", 1, "^\\s*[a-z-]+:\\s*[^;{}\\n]+;\\s*$", 2, "^\\s*([.#][\\w-]+|\\*|:root|body|html|@media[^{\\n]*)[^;{}=\\n]*\\{",
                    1, ":\\s*(#[0-9a-fA-F]{3,8}|[\\d.]+(px|rem|em|%|vh|vw))\\b"),
            language("x.toml", 2, "^\\[\\[?[\\w.\"-]+\\]\\]?\\s*$", 1, "^[\\w.-]+ ?= ?(\"|\\[|\\d|true|false)"),
            language("x.md", 6, "^```\\w*\\s*$", 1, "^#{1,6} \\S", 1, "^\\s*[-*] \\S", 2, "\\[[^\\]\\n]+\\]\\([^)\\n]+\\)", 1, "\\*\\*\\S", 1, "^\\|.*\\|\\s*$"),
            language("Dockerfile", 2, "^FROM [\\w./:-]+( (AS|as) \\w+)?\\s*$", 2, "^(RUN|COPY|ADD|ENTRYPOINT|CMD|WORKDIR|EXPOSE) \\S"));

    private LanguageGuess() {
    }

    /** Points and expressions by turns. */
    private static Language language(String file, Object... signs) {
        List<Sign> all = new ArrayList<>();
        for (int i = 0; i < signs.length; i += 2) {
            all.add(new Sign((Integer) signs[i], Pattern.compile((String) signs[i + 1], Pattern.MULTILINE)));
        }
        return new Language(file, all);
    }

    /**
     * NetBeans' type for the text, null: not sure, or NetBeans has no editor for it. {@code whole}: the last line is
     * complete, too; else it is being typed. Not on the EDT.
     */
    public static String mime(String text, boolean whole) {
        String name = file(text, whole);
        if (name == null) {
            return null;
        }
        try {
            FileObject file = FileUtil.createMemoryFileSystem().getRoot().createData(name);
            try (Writer out = new java.io.OutputStreamWriter(file.getOutputStream(), java.nio.charset.StandardCharsets.UTF_8)) {
                out.write(text); // some types are known by what is in the file
            }
            String mime = file.getMIMEType();
            return LanguageMode.languages().stream().anyMatch(l -> l.mime().equals(mime)) ? mime : null;
        } catch (IOException ex) {
            LOG.log(Level.INFO, name, ex);
            return null;
        }
    }

    /** The name of a file with such a text; null: not sure. */
    static String file(String text, boolean whole) {
        String all = text.strip();
        if (all.length() < 5) {
            return null;
        }
        String known = byStart(all);
        if (known != null) {
            return known;
        }
        String lines = whole ? text : text.substring(0, text.lastIndexOf('\n') + 1);
        lines = lines.substring(0, Math.min(MAX, lines.length()));
        String best = isYaml(lines) ? "x.yaml" : null;
        int most = best == null ? ENOUGH - 1 : ENOUGH;
        for (Language l : LANGUAGES) {
            int points = 0;
            for (Sign s : l.signs()) {
                Matcher m = s.pattern().matcher(lines);
                points += m.find() ? m.find() ? 2 * s.points() : s.points() : 0;
            }
            if (points > most) {
                most = points;
                best = l.file();
            }
        }
        return best;
    }

    /** What the first characters tell. */
    private static String byStart(String text) {
        Matcher script = SCRIPT.matcher(text.lines().findFirst().orElse(""));
        if (script.matches()) {
            return switch (script.group(1)) {
                case "python" -> "x.py";
                case "node" -> "x.js";
                case "ruby" -> "x.rb";
                case "perl" -> "x.pl";
                case "php" -> "x.php";
                case "pwsh" -> "x.ps1";
                default -> "x.sh";
            };
        }
        if (text.startsWith("<?xml")) {
            return "x.xml";
        }
        if (text.startsWith("<?php")) {
            return "x.php";
        }
        if (text.regionMatches(true, 0, "<!doctype html", 0, 14)) {
            return "x.html";
        }
        if (text.startsWith("diff --git ") || text.startsWith("--- ") && text.contains("\n+++ ")) {
            return "x.diff";
        }
        Matcher tag = TAG.matcher(text);
        if (tag.matches() && text.endsWith(">")) {
            return tag.group(1).equals("template") && text.contains("<script") ? "x.vue"
                    : HTML.matcher(tag.group(1)).matches() ? "x.html" : "x.xml";
        }
        return isJson(text) ? "x.json" : null;
    }

    private static boolean isJson(String text) {
        if (!text.startsWith("{") && !text.startsWith("[") || !text.contains("\"")) {
            return false;
        }
        try {
            new JSONParser().parse(text);
            return true;
        } catch (ParseException | RuntimeException | Error ex) { // its lexer throws an Error for some characters
            return false;
        }
    }

    /** Every line is a key, an entry of a list, or goes on with one: anything else has too few signs of its own. */
    private static boolean isYaml(String text) {
        int keys = 0;
        for (String line : text.lines().toList()) {
            if (line.matches("\\s*(- )?[\\w./\"'-]+:( [^{;]*)?")) {
                keys++;
            } else if (!line.isBlank() && !line.matches("\\s*(#.*|- .*|---)") && !(keys > 0 && line.matches("\\s{2,}[^;{}]*"))) {
                return false;
            }
        }
        return keys > 1;
    }
}
