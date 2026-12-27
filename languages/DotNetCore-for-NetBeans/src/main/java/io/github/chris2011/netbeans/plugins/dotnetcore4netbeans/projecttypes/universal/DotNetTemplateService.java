package io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.projecttypes.universal;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.options.DotnetCliOptions;

/**
 * Service to discover and manage .NET CLI project templates.
 * Singleton service that can preload templates at IDE startup.
 */
public class DotNetTemplateService {
    private static final Logger LOG = Logger.getLogger(DotNetTemplateService.class.getName());
    private static final DotNetTemplateService INSTANCE = new DotNetTemplateService();

    // Pattern to parse dotnet new list output
    private static final Pattern TEMPLATE_PATTERN = Pattern.compile(
        "^(.+?)\\s{2,}(.+?)\\s{2,}(\\[.+?\\])\\s{2,}(.+)$"
    );

    private volatile List<DotNetTemplate> cachedTemplates = null;
    private volatile boolean isLoading = false;

    private DotNetTemplateService() {
        // Private constructor for singleton
    }

    /**
     * Get the singleton instance of the template service.
     */
    public static DotNetTemplateService getInstance() {
        return INSTANCE;
    }

    /**
     * Preload templates in background (called at IDE startup).
     */
    public void preloadTemplates() {
        if (cachedTemplates != null || isLoading) {
            return; // Already loaded or loading
        }

        isLoading = true;
        try {
            loadTemplatesFromCli();
        } finally {
            isLoading = false;
        }
    }

    public CompletableFuture<List<DotNetTemplate>> getAvailableTemplatesAsync() {
        return CompletableFuture.supplyAsync(() -> {
            if (cachedTemplates != null) {
                return cachedTemplates;
            }
            return loadTemplatesFromCli();
        });
    }

    public List<DotNetTemplate> getAvailableTemplates() {
        if (cachedTemplates != null) {
            return cachedTemplates;
        }
        return loadTemplatesFromCli();
    }

    public Map<String, List<DotNetTemplate>> getTemplatesByCategory() {
        List<DotNetTemplate> templates = getAvailableTemplates();
        return templates.stream()
                .collect(Collectors.groupingBy(DotNetTemplate::getCategory));
    }

    public List<String> getAvailableCategories() {
        return new ArrayList<>(getTemplatesByCategory().keySet());
    }

    public List<DotNetTemplate> getTemplatesForCategory(String category) {
        Map<String, List<DotNetTemplate>> templatesByCategory = getTemplatesByCategory();
        return templatesByCategory.getOrDefault(category, new ArrayList<>());
    }

    public DotNetTemplate findTemplateByShortName(String shortName) {
        return getAvailableTemplates().stream()
                .filter(t -> t.getShortName().equals(shortName))
                .findFirst()
                .orElse(null);
    }

    private List<DotNetTemplate> loadTemplatesFromCli() {
        List<DotNetTemplate> templates = new ArrayList<>();

        System.out.println("[DotNet Template Service] loadTemplatesFromCli() called");

        Process process = null;
        try {
            // Get CLI path dynamically (may change via options)
            String dotnetCli = DotnetCliOptions.getInstance().getDotnetCli();
            System.out.println("[DotNet Template Service] CLI path: " + dotnetCli);

            if (dotnetCli == null || dotnetCli.trim().isEmpty()) {
                LOG.warning("No .NET CLI path configured, returning empty template list");
                System.err.println("[DotNet Template Service] ERROR: No CLI configured!");
                return templates; // Return empty list instead of defaults
            }

            System.out.println("[DotNet Template Service] Executing: " + dotnetCli + " new list");
            ProcessBuilder pb = new ProcessBuilder(dotnetCli, "new", "list");
            pb.redirectErrorStream(true);
            process = pb.start();
            System.out.println("[DotNet Template Service] Process started, reading output IMMEDIATELY...");

            try {
                // CRITICAL FIX: Read output WHILE process is running, not after!
                // If we wait for process to finish first, it can block waiting for us to read the output buffer
                System.out.println("[DotNet Template Service] Parsing output...");
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                    String line;
                    boolean inTemplateSection = false;
                    int lineCount = 0;

                    while ((line = reader.readLine()) != null) {
                        lineCount++;
                        System.out.println("[DotNet Template Service] >>> Line " + lineCount + ": " + line);

                        // Skip until we find the template table header
                        if (line.contains("Vorlagenname") || line.contains("Template Name")) {
                            System.out.println("[DotNet Template Service] ✓ Found template header at line " + lineCount);
                            inTemplateSection = true;
                            String separatorLine = reader.readLine(); // Skip separator line (dashes)
                            lineCount++;
                            System.out.println("[DotNet Template Service] >>> Line " + lineCount + " (separator): " + separatorLine);
                            continue;
                        }

                        if (!inTemplateSection) {
                            continue; // Skip header lines
                        }

                        if (line.trim().isEmpty()) {
                            System.out.println("[DotNet Template Service] Empty line, template section ended");
                            break; // Empty line = end of template section
                        }

                        DotNetTemplate template = parseTemplateLine(line);
                        if (template != null) {
                            templates.add(template);
                            System.out.println("[DotNet Template Service]   ✓ Parsed: " + template.getDisplayName() + " (" + template.getShortName() + ")");
                        } else {
                            System.err.println("[DotNet Template Service]   ✗ Failed to parse line: " + line);
                        }
                    }
                    System.out.println("[DotNet Template Service] Total lines read: " + lineCount);
                    System.out.println("[DotNet Template Service] Total templates parsed: " + templates.size());
                }

                // NOW wait for process to finish (after reading output!)
                System.out.println("[DotNet Template Service] Waiting for process to complete...");
                boolean finished = process.waitFor(5, java.util.concurrent.TimeUnit.SECONDS);
                if (!finished) {
                    LOG.warning("Template loading timed out after reading output, destroying process");
                    System.err.println("[DotNet Template Service] WARNING: Process still running after 5 seconds, force-killing...");
                    process.destroyForcibly();
                }

                int exitCode = process.exitValue();
                System.out.println("[DotNet Template Service] Process exited with code: " + exitCode);

                if (exitCode != 0) {
                    LOG.warning("dotnet new list exited with code: " + exitCode + ", but continuing with parsed templates");
                    System.err.println("[DotNet Template Service] WARNING: Non-zero exit code, but we parsed " + templates.size() + " templates");
                }
            } finally {
                // Ensure process cleanup
                if (process != null && process.isAlive()) {
                    System.out.println("[DotNet Template Service] Cleaning up process...");
                    process.destroyForcibly();
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt(); // Restore interrupted status
            LOG.log(Level.WARNING, "Template loading was interrupted, returning empty template list", e);
            System.err.println("[DotNet Template Service] ERROR: Loading interrupted!");
            e.printStackTrace();
            return templates; // Return empty list instead of defaults
        } catch (Exception e) {
            LOG.log(Level.SEVERE, "Failed to load .NET CLI templates, returning empty template list", e);
            System.err.println("[DotNet Template Service] ERROR: Exception during loading!");
            e.printStackTrace();
            return templates; // Return empty list instead of defaults
        }

        cachedTemplates = templates;
        LOG.info("Loaded " + templates.size() + " .NET CLI templates");
        System.out.println("[DotNet Template Service] ✓ Successfully loaded " + templates.size() + " templates!");
        return templates;
    }

    private DotNetTemplate parseTemplateLine(String line) {
        if (line == null || line.trim().isEmpty()) {
            return null;
        }

        try {
            Matcher matcher = TEMPLATE_PATTERN.matcher(line);
            if (matcher.find() && matcher.groupCount() >= 4) {
                String displayName = matcher.group(1) != null ? matcher.group(1).trim() : "";
                String shortName = matcher.group(2) != null ? matcher.group(2).trim() : "";
                String languages = matcher.group(3) != null ? matcher.group(3).trim() : "[C#]";
                String tags = matcher.group(4) != null ? matcher.group(4).trim() : "";

                System.out.println("[DotNet Template Service]     Regex matched!");
                System.out.println("[DotNet Template Service]       Display: '" + displayName + "'");
                System.out.println("[DotNet Template Service]       Short:   '" + shortName + "'");
                System.out.println("[DotNet Template Service]       Lang:    '" + languages + "'");
                System.out.println("[DotNet Template Service]       Tags:    '" + tags + "'");

                // Skip empty or invalid templates
                if (displayName.isEmpty() || shortName.isEmpty()) {
                    System.err.println("[DotNet Template Service]     ERROR: Empty name or shortname!");
                    return null;
                }

                return new DotNetTemplate(displayName, shortName, languages, tags);
            } else {
                System.err.println("[DotNet Template Service]     ERROR: Regex did NOT match! Groups: " + matcher.groupCount());
                System.err.println("[DotNet Template Service]     Line was: '" + line + "'");
                System.err.println("[DotNet Template Service]     Pattern: " + TEMPLATE_PATTERN.pattern());
            }
        } catch (Exception e) {
            LOG.log(Level.FINE, "Failed to parse template line: " + line, e);
            System.err.println("[DotNet Template Service]     EXCEPTION parsing: " + e.getMessage());
            e.printStackTrace();
        }
        return null;
    }

    // Commented out - all templates should come from dotnet CLI
    // Users must configure dotnet CLI to see available templates
    /*
    private List<DotNetTemplate> getDefaultTemplates() {
        List<DotNetTemplate> defaults = new ArrayList<>();
        defaults.add(new DotNetTemplate("Console Application", "console", "[C#],F#,VB", "Common/Console"));
        defaults.add(new DotNetTemplate("Class Library", "classlib", "[C#],F#,VB", "Common/Library"));
        defaults.add(new DotNetTemplate("ASP.NET Core Web API", "webapi", "[C#],F#", "Web/WebAPI"));
        defaults.add(new DotNetTemplate("ASP.NET Core Web App", "webapp", "[C#]", "Web/MVC/Razor Pages"));
        defaults.add(new DotNetTemplate("Blazor WebAssembly App", "blazorwasm", "[C#]", "Web/Blazor/WebAssembly/PWA"));
        defaults.add(new DotNetTemplate("Windows Forms App", "winforms", "[C#],VB", "Common/WinForms"));
        defaults.add(new DotNetTemplate("WPF Application", "wpf", "[C#],VB", "Common/WPF"));
        defaults.add(new DotNetTemplate("xUnit Test Project", "xunit", "[C#],F#,VB", "Test/xUnit"));
        defaults.add(new DotNetTemplate("Solution File", "sln", "", "Solution"));
        return defaults;
    }
    */

    public void refreshTemplates() {
        cachedTemplates = null;
        loadTemplatesFromCli();
    }

    /**
     * Get parameters for a specific template by calling 'dotnet new <template> --help'.
     */
    public List<DotNetTemplateParameter> getTemplateParameters(String shortName) {
        List<DotNetTemplateParameter> parameters = new ArrayList<>();
        System.out.println("[DotNet Template Service] ========================================");
        System.out.println("[DotNet Template Service] Getting parameters for template: " + shortName);
        System.out.println("[DotNet Template Service] ========================================");

        Process process = null;
        try {
            String dotnetCli = DotnetCliOptions.getInstance().getDotnetCli();
            if (dotnetCli == null || dotnetCli.trim().isEmpty()) {
                LOG.warning("No .NET CLI path configured");
                return parameters;
            }

            System.out.println("[DotNet Template Service] Executing: " + dotnetCli + " new " + shortName + " --help");
            ProcessBuilder pb = new ProcessBuilder(dotnetCli, "new", shortName, "--help");
            pb.redirectErrorStream(true);
            process = pb.start();

            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                String line;
                boolean inOptionsSection = false;
                int lineCount = 0;

                while ((line = reader.readLine()) != null) {
                    lineCount++;
                    System.out.println("[DotNet Template Service] >>> Line " + lineCount + ": " + line);

                    // Look for options/parameters section
                    if (line.trim().toLowerCase().contains("optionen:") ||
                        line.trim().toLowerCase().contains("options:") ||
                        line.trim().toLowerCase().contains("parameter")) {
                        System.out.println("[DotNet Template Service] ✓ Found options section");
                        inOptionsSection = true;
                        continue;
                    }

                    if (inOptionsSection && line.trim().isEmpty()) {
                        System.out.println("[DotNet Template Service] Empty line, options section ended");
                        break;
                    }

                    if (inOptionsSection && line.trim().startsWith("-")) {
                        DotNetTemplateParameter param = parseParameterLine(line);
                        if (param != null) {
                            parameters.add(param);
                            System.out.println("[DotNet Template Service]   ✓ Parsed parameter: " + param.getName());
                        }
                    }
                }

                System.out.println("[DotNet Template Service] Total parameters found: " + parameters.size());
            }

            boolean finished = process.waitFor(5, java.util.concurrent.TimeUnit.SECONDS);
            if (!finished) {
                System.err.println("[DotNet Template Service] WARNING: Process timed out");
                process.destroyForcibly();
            }

        } catch (Exception e) {
            LOG.log(Level.SEVERE, "Failed to get template parameters", e);
            System.err.println("[DotNet Template Service] ERROR: " + e.getMessage());
            e.printStackTrace();
        } finally {
            if (process != null && process.isAlive()) {
                process.destroyForcibly();
            }
        }

        System.out.println("[DotNet Template Service] ========================================");
        return parameters;
    }

    private DotNetTemplateParameter parseParameterLine(String line) {
        try {
            // Example line: "  --Framework <FRAMEWORK>     The target framework for the project."
            // Or: "  -f|--framework <FRAMEWORK>   The target framework for the project."

            String trimmed = line.trim();
            if (!trimmed.startsWith("-")) {
                return null;
            }

            System.out.println("[DotNet Template Service]     Parsing param line: " + trimmed);

            // Extract parameter name (everything before the description)
            String[] parts = trimmed.split("\\s{2,}"); // Split by 2+ spaces
            if (parts.length < 2) {
                return null;
            }

            String paramPart = parts[0]; // e.g., "--Framework <FRAMEWORK>" or "-f|--framework <FRAMEWORK>"
            String description = parts.length > 1 ? parts[1] : "";

            // Extract the actual parameter name (remove short forms, angle brackets)
            String paramName = paramPart;
            if (paramName.contains("|")) {
                // Take the long form: "-f|--framework" -> "--framework"
                String[] variants = paramName.split("\\|");
                for (String v : variants) {
                    if (v.trim().startsWith("--")) {
                        paramName = v.trim();
                        break;
                    }
                }
            }

            // Remove leading dashes
            paramName = paramName.replaceFirst("^-+", "");

            // Remove type information like <FRAMEWORK>
            paramName = paramName.replaceAll("<[^>]+>", "").trim();

            if (paramName.isEmpty()) {
                return null;
            }

            System.out.println("[DotNet Template Service]       Param name: " + paramName);
            System.out.println("[DotNet Template Service]       Description: " + description);

            // For now, create basic parameter (we can enhance this later with type detection)
            return new DotNetTemplateParameter(
                paramName,
                description,
                "string",
                null,
                new ArrayList<>(),
                false
            );

        } catch (Exception e) {
            System.err.println("[DotNet Template Service]     ERROR parsing parameter: " + e.getMessage());
            return null;
        }
    }
}