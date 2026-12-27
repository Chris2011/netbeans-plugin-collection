package io.github.chris2011.netbeans.plugins.common.nbjsonschema;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Ermittelt das passende JSON-Schema anhand des Dateinamens oder Pfads.
 * Unterstützt verschiedene Matching-Strategien: exakte Namen, Patterns und Pfad-basierte Regeln.
 */
public class FilenameMatcher {

    // Map von Dateiname -> Schema-URL (von schemastore.org)
    private static final Map<String, String> EXACT_MATCHES = new HashMap<>();

    // Map von Pattern -> Schema-URL für flexible Matches
    private static final Map<Pattern, String> PATTERN_MATCHES = new HashMap<>();

    static {
        // Standard npm/node Dateien
        EXACT_MATCHES.put("package.json", "https://json.schemastore.org/package.json");
        EXACT_MATCHES.put("package-lock.json", "https://json.schemastore.org/package-lock.json");
        EXACT_MATCHES.put("tsconfig.json", "https://json.schemastore.org/tsconfig.json");
        EXACT_MATCHES.put("jsconfig.json", "https://json.schemastore.org/jsconfig.json");

        // TypeScript/JavaScript Build Tools
        EXACT_MATCHES.put("webpack.config.json", "https://json.schemastore.org/webpack.json");
        EXACT_MATCHES.put("babel.config.json", "https://json.schemastore.org/babelrc.json");
        EXACT_MATCHES.put(".babelrc", "https://json.schemastore.org/babelrc.json");
        EXACT_MATCHES.put(".eslintrc", "https://json.schemastore.org/eslintrc.json");
        EXACT_MATCHES.put(".eslintrc.json", "https://json.schemastore.org/eslintrc.json");
        EXACT_MATCHES.put(".prettierrc", "https://json.schemastore.org/prettierrc.json");
        EXACT_MATCHES.put(".prettierrc.json", "https://json.schemastore.org/prettierrc.json");

        // CI/CD Pipelines
        EXACT_MATCHES.put(".travis.yml", "https://json.schemastore.org/travis.json");
        EXACT_MATCHES.put("azure-pipelines.yml", "https://json.schemastore.org/azure-pipelines.json");
        EXACT_MATCHES.put("gitlab-ci.yml", "https://json.schemastore.org/gitlab-ci.json");
        EXACT_MATCHES.put(".gitlab-ci.yml", "https://json.schemastore.org/gitlab-ci.json");
        EXACT_MATCHES.put("bitbucket-pipelines.yml", "https://json.schemastore.org/bitbucket-pipelines.json");

        // GitHub
        EXACT_MATCHES.put("dependabot.yml", "https://json.schemastore.org/dependabot-2.0.json");

        // Docker & Kubernetes
        EXACT_MATCHES.put("docker-compose.yml", "https://json.schemastore.org/docker-compose.json");
        EXACT_MATCHES.put("docker-compose.yaml", "https://json.schemastore.org/docker-compose.json");
        EXACT_MATCHES.put("Dockerfile", "https://json.schemastore.org/dockerfile.json");

        // VS Code
        EXACT_MATCHES.put("settings.json", "https://json.schemastore.org/vscode-settings.json");
        EXACT_MATCHES.put("launch.json", "https://json.schemastore.org/vscode-launch.json");
        EXACT_MATCHES.put("tasks.json", "https://json.schemastore.org/vscode-tasks.json");
        EXACT_MATCHES.put("extensions.json", "https://json.schemastore.org/vscode-extensions.json");

        // .NET
        EXACT_MATCHES.put("project.json", "https://json.schemastore.org/project.json");
        EXACT_MATCHES.put("global.json", "https://json.schemastore.org/global.json");
        EXACT_MATCHES.put("launchSettings.json", "https://json.schemastore.org/launchsettings.json");
        EXACT_MATCHES.put("appsettings.json", "https://json.schemastore.org/appsettings.json");

        // Python
        EXACT_MATCHES.put("pyproject.toml", "https://json.schemastore.org/pyproject.json");

        // Java/Maven/Gradle (falls JSON-basiert)
        EXACT_MATCHES.put("pom.xml", "https://json.schemastore.org/pom.json");

        // Pattern-basierte Matches
        PATTERN_MATCHES.put(Pattern.compile("^appsettings\\..+\\.json$"), "https://json.schemastore.org/appsettings.json");
        PATTERN_MATCHES.put(Pattern.compile("^tsconfig\\..+\\.json$"), "https://json.schemastore.org/tsconfig.json");
        PATTERN_MATCHES.put(Pattern.compile(".*\\.azure-pipelines\\.ya?ml$"), "https://json.schemastore.org/azure-pipelines.json");

        // GitHub Workflows
        PATTERN_MATCHES.put(Pattern.compile("^\\.github/workflows/.*\\.ya?ml$"), "https://json.schemastore.org/github-workflow.json");
    }

    /**
     * Ermittelt die Schema-URL für eine gegebene Datei.
     *
     * @param filename Der Dateiname (z.B. "package.json")
     * @param relativePath Der relative Pfad zur Datei (z.B. ".github/workflows/build.yml")
     * @return Optional mit der Schema-URL, wenn ein Match gefunden wurde
     */
    public static Optional<String> getSchemaUrl(String filename, String relativePath) {
        // 1. Exakte Übereinstimmung mit Dateinamen
        if (EXACT_MATCHES.containsKey(filename)) {
            return Optional.of(EXACT_MATCHES.get(filename));
        }

        // 2. Pattern-basierte Übereinstimmung mit relativem Pfad
        String normalizedPath = relativePath.replace('\\', '/');
        for (Map.Entry<Pattern, String> entry : PATTERN_MATCHES.entrySet()) {
            if (entry.getKey().matcher(normalizedPath).matches()) {
                return Optional.of(entry.getValue());
            }
        }

        // 3. Pattern-basierte Übereinstimmung nur mit Dateinamen
        for (Map.Entry<Pattern, String> entry : PATTERN_MATCHES.entrySet()) {
            if (entry.getKey().matcher(filename).matches()) {
                return Optional.of(entry.getValue());
            }
        }

        return Optional.empty();
    }

    /**
     * Ermittelt die Schema-URL nur anhand des Dateinamens.
     */
    public static Optional<String> getSchemaUrl(String filename) {
        return getSchemaUrl(filename, filename);
    }

    /**
     * Fügt eine neue exakte Übereinstimmung hinzu (für Erweiterungen).
     */
    public static void registerExactMatch(String filename, String schemaUrl) {
        EXACT_MATCHES.put(filename, schemaUrl);
    }

    /**
     * Fügt eine neue Pattern-basierte Übereinstimmung hinzu (für Erweiterungen).
     */
    public static void registerPatternMatch(Pattern pattern, String schemaUrl) {
        PATTERN_MATCHES.put(pattern, schemaUrl);
    }
}
