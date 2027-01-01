package io.github.chris2011.netbeans.common.scratch;

import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/** A language to choose for a scratch file: its name and the extension of its files. */
record ScratchLanguage(String name, String extension) {

    static final List<ScratchLanguage> ALL = Stream.of("ANTLRv3:g", "ANTLRv4:g4", "Assembler:asm", "Batch:bat", "C:c", "C#:cs", "C++:cpp",
            "CSS:css", "Clojure:clj", "CoffeeScript:coffee", "Dockerfile:dockerfile", "Freemarker:ftl", "Galen:gspec", "GLSL:glsl",
            "Go:go", "Groovy:groovy", "HAML:haml", "Handlebars:hbs", "HTML:html", "Ini:ini", "Jade/Pug:pug", "Java:java",
            "JavaScript:js", "JavaScript React:jsx", "JSP:jsp", "JSON:json", "Kotlin:kt", "Less:less", "LISP:lisp", "Lua:lua",
            "Makefile:makefile", "Markdown:md", "NetBeans Mind Map:mmd", "Perl:pl", "PHP:php", "Plain Text:txt", "PLSQL:plsql",
            "Puppet:pp", "Python:py", "R:r", "Ruby:rb", "Rust:rs", "Sass:sass", "Scala:scala", "Scss:scss", "Smarty:tpl", "SQL:sql",
            "Shell Script:sh", "Tex:tex", "Twig:twig", "TypeScript:ts", "TypeScript React:tsx", "Vue:vue", "XML:xml", "XSL:xsl",
            "YAML:yaml").map(s -> new ScratchLanguage(s.substring(0, s.indexOf(':')), s.substring(s.indexOf(':') + 1))).toList();

    /** Those with the text in the name or as their extension. */
    static List<ScratchLanguage> matching(String text) {
        String t = text.trim().toLowerCase(Locale.ROOT);
        return ALL.stream().filter(l -> l.name.toLowerCase(Locale.ROOT).contains(t) || l.extension.equals(t)).toList();
    }

    /** The folder of its files. */
    String folder() {
        return name.replace('/', '-');
    }

    /** For the list, what was typed is bold: "Java (.java)". */
    String label(String typed) {
        String t = typed.trim();
        int at = t.isEmpty() ? -1 : name.toLowerCase(Locale.ROOT).indexOf(t.toLowerCase(Locale.ROOT));
        String shown = at < 0 ? name : name.substring(0, at) + "<b>" + name.substring(at, at + t.length()) + "</b>" + name.substring(at + t.length());
        return "<html>" + shown + " (." + extension + ")";
    }
}
