package io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.projecttypes.universal;

import java.util.List;
import java.util.Locale;
import javax.swing.Icon;
import org.openide.util.ImageUtilities;

/** Icons for the templates and categories of the wizard. The CLI has none, but its tags are the same in every language. */
final class TemplateIcons {

    private static final String FOLDER = "io/github/chris2011/netbeans/plugins/dotnetcore4netbeans/projecttypes/universal/icons/";

    /** Part of the short name or of a tag, and its icon. The first match wins: a Blazor template has the tag Web, too. */
    private static final List<String[]> RULES = List.of(
            new String[] {"playwright", "playwright"}, new String[] {"test", "test"}, new String[] {"nunit", "test"},
            new String[] {"angular", "angular"}, new String[] {"react", "react"}, new String[] {"library", "library"},
            new String[] {"classlib", "library"}, new String[] {"blazor", "blazor"}, new String[] {"grpc", "grpc"},
            new String[] {"webapi", "api"}, new String[] {"worker", "worker"}, new String[] {"maui", "mobile"},
            new String[] {"android", "mobile"}, new String[] {"ios", "mobile"}, new String[] {"winforms", "windows"},
            new String[] {"wpf", "desktop"}, new String[] {"console", "console"}, new String[] {"web", "web"},
            new String[] {"solution", "solution"});

    private TemplateIcons() {
    }

    static Icon of(DotNetTemplate template) {
        return load(name(template));
    }

    static Icon ofCategory(String category) {
        return load(categoryName(category));
    }

    static String name(DotNetTemplate template) {
        String text = (template.getShortName() + "/" + String.join("/", template.getTags())).toLowerCase(Locale.ROOT);
        return RULES.stream().filter(rule -> text.contains(rule[0])).map(rule -> rule[1]).findFirst().orElse("other");
    }

    static String categoryName(String category) {
        return switch (category) {
            case "Console Applications" -> "console";
            case "Libraries" -> "library";
            case "Web Development" -> "web";
            case "Desktop Development" -> "desktop";
            case "Mobile Development" -> "mobile";
            case "Testing" -> "test";
            case "Services" -> "grpc";
            case "Solution" -> "solution";
            default -> "other";
        };
    }

    private static Icon load(String name) {
        return ImageUtilities.loadImageIcon(FOLDER + name + ".svg", false);
    }
}
