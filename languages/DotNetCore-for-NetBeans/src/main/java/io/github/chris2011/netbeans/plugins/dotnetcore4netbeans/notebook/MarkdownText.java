package io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.notebook;

import com.vladsch.flexmark.ext.tables.TablesExtension;
import com.vladsch.flexmark.html.HtmlRenderer;
import com.vladsch.flexmark.parser.Parser;
import com.vladsch.flexmark.util.data.MutableDataSet;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** The text of a cell as HTML that is safe to show: showing a notebook must not reach the network or create objects. */
final class MarkdownText {

    private static final List<TablesExtension> EXTENSIONS = List.of(TablesExtension.create());
    private static final Parser PARSER = Parser.builder(
            new MutableDataSet().set(TablesExtension.MIN_SEPARATOR_DASHES, 1)).extensions(EXTENSIONS).build();
    private static final HtmlRenderer RENDERER = HtmlRenderer.builder().extensions(EXTENSIONS).escapeHtml(true).build();
    private static final Pattern IMAGE = Pattern.compile("<img src=\"([^\"]*)\" alt=\"([^\"]*)\"[^>]*>");
    /** Below the folder of the notebook. */
    private static final Pattern LOCAL = Pattern.compile("[\\w. -][^:\\\\]*");

    private MarkdownText() {
    }

    static String toHtml(String markdown) {
        String html = RENDERER.render(PARSER.parse(markdown))
                .replace("<table>", "<table border=\"1\" cellspacing=\"0\" cellpadding=\"4\">");
        return IMAGE.matcher(html).replaceAll(found -> Matcher.quoteReplacement(
                LOCAL.matcher(found.group(1)).matches() ? found.group() : "[" + found.group(2) + "]"));
    }
}
