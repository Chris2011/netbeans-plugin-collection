package io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.projecttypes.universal;

import io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.executables.DotnetSdk;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.openide.util.RequestProcessor;

/**
 * The project templates of the .NET CLI and their parameters. Everything is asked once and kept; the IDE asks for the
 * list when it starts, so that it is there when the user opens the wizard.
 */
public class DotNetTemplateService {

    private static final Logger LOG = Logger.getLogger(DotNetTemplateService.class.getName());
    private static final RequestProcessor RP = new RequestProcessor(DotNetTemplateService.class.getName(), 3);
    private static final DotNetTemplateService INSTANCE = new DotNetTemplateService();
    // "  -f, --framework <net8.0|net9.0>  The target framework": the long name, then the text after the columns
    private static final Pattern OPTION = Pattern.compile("^\\s+(?:-{1,2}[\\w:]+(?:, |\\|))*--([\\w:-]+)(?: <([^>]*)>)?(?:\\s{2,}(.*))?$");

    static final List<String> NET_FRAMEWORKS = List.of("net481", "net48", "net472", "net462");
    private static final Set<String> NET_FRAMEWORK_TEMPLATES = Set.of("console", "classlib", "wpf", "wpflib",
            "wpfcustomcontrollib", "wpfusercontrollib", "winforms", "winformslib", "winformscontrollib");

    private final Map<String, CompletableFuture<List<DotNetTemplateParameter>>> parameters = new ConcurrentHashMap<>();
    private CompletableFuture<List<DotNetTemplate>> templates;

    private DotNetTemplateService() {
    }

    public static DotNetTemplateService getInstance() {
        return INSTANCE;
    }

    /** Starts to load the templates, and the parameters of the console application: its wizard opens with them. */
    public void preloadTemplates() {
        getAvailableTemplatesAsync();
        parametersAsync("console");
    }

    public synchronized CompletableFuture<List<DotNetTemplate>> getAvailableTemplatesAsync() {
        if (templates == null || templates.isCompletedExceptionally()) { // no CLI until now, or it failed
            templates = CompletableFuture.supplyAsync(() -> parseTemplates(DotnetSdk.run("new", "list", "--type", "project")), RP);
        }
        return templates;
    }

    /** Waits for the CLI, not for the event thread. Empty when the CLI does not work. */
    public List<DotNetTemplate> getAvailableTemplates() {
        return waitFor(getAvailableTemplatesAsync());
    }

    public Map<String, List<DotNetTemplate>> getTemplatesByCategory() {
        return getAvailableTemplates().stream().collect(Collectors.groupingBy(DotNetTemplate::getCategory));
    }

    /** Waits for the CLI unless {@link #parametersAsync} is through. */
    public List<DotNetTemplateParameter> getTemplateParameters(String shortName) {
        return waitFor(parametersAsync(shortName));
    }

    CompletableFuture<List<DotNetTemplateParameter>> parametersAsync(String shortName) {
        return parameters.compute(shortName, (name, known) -> known != null && !known.isCompletedExceptionally() ? known
                : CompletableFuture.supplyAsync(
                        () -> withNetFramework(name, parseParameters(DotnetSdk.run("new", name, "--help"))), RP));
    }

    /** These templates of the SDK also create projects for .NET Framework, but their help does not say so. */
    static List<DotNetTemplateParameter> withNetFramework(String template, List<DotNetTemplateParameter> parameters) {
        if (!NET_FRAMEWORK_TEMPLATES.contains(template)) {
            return parameters;
        }
        return parameters.stream().map(p -> !p.getName().equals("framework") ? p : new DotNetTemplateParameter(p.getName(),
                p.getDescription(), p.getType(), p.getDefaultValue(),
                Stream.concat(p.getChoices().stream(), NET_FRAMEWORKS.stream()).toList(), p.isRequired())).toList();
    }

    private static <T> List<T> waitFor(CompletableFuture<List<T>> future) {
        try {
            return future.join();
        } catch (RuntimeException ex) {
            LOG.log(Level.WARNING, "The .NET CLI did not answer", ex);
            return List.of();
        }
    }

    /** Reads the table. The line of dashes below the header says where each column starts. */
    static List<DotNetTemplate> parseTemplates(List<String> lines) {
        List<DotNetTemplate> result = new ArrayList<>();
        int[] columns = null;
        for (String line : lines) {
            if (columns == null) {
                if (line.startsWith("---")) {
                    columns = Pattern.compile("-+").matcher(line).results().mapToInt(m -> m.start()).toArray();
                }
            } else if (line.isBlank()) {
                break;
            } else if (columns.length >= 4) {
                String shortName = column(line, columns, 1).split(",")[0]; // some have several, each of them works
                result.add(new DotNetTemplate(column(line, columns, 0), shortName, column(line, columns, 2),
                        column(line, columns, 3)));
            }
        }
        return result;
    }

    private static String column(String line, int[] columns, int index) {
        int end = index + 1 < columns.length ? Math.min(columns[index + 1], line.length()) : line.length();
        return columns[index] >= end ? "" : line.substring(columns[index], end).strip();
    }

    /** Reads what stands below "Template options:"; the options above it belong to every template. */
    static List<DotNetTemplateParameter> parseParameters(List<String> lines) {
        List<DotNetTemplateParameter> result = new ArrayList<>();
        int start = lines.indexOf("Template options:");
        for (int i = start + 1; start >= 0 && i < lines.size(); i++) {
            Matcher option = OPTION.matcher(lines.get(i));
            if (option.matches()) {
                String type = "";
                String usual = null;
                for (int d = i + 1; d < lines.size() && !OPTION.matcher(lines.get(d)).matches(); d++) {
                    String detail = lines.get(d).strip();
                    type = detail.startsWith("Type: ") ? detail.substring(6) : type;
                    usual = detail.startsWith("Default: ") ? detail.substring(9) : usual;
                }
                List<String> choices = type.equals("choice") && option.group(2) != null
                        ? List.of(option.group(2).split("\\|")) : List.of();
                String text = option.group(3) == null ? "" : option.group(3).strip();
                result.add(new DotNetTemplateParameter(option.group(1), text, type, usual, choices, false));
            }
        }
        return result;
    }
}
