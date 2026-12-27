package io.github.chris2011.netbeans.plugins.textmate.languages;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.openide.modules.ModuleInstall;

/**
 * Installs TextMate language support to NetBeans.
 * Merges with existing languages and only removes plugin languages on uninstall.
 */
public class Installer extends ModuleInstall {

    private static final Logger LOG = Logger.getLogger(Installer.class.getName());
    private static final String RESOURCE_BASE = "io/github/chris2011/netbeans/plugins/textmate/languages/";
    private static final String PLUGIN_IDS_FILE = "textmate-plugin-language-ids.txt";

    @Override
    public void restored() {
        LOG.info("TextMate Languages Plugin: Starting installation...");

        try {
            Path configDir = getNetBeansConfigDir();
            if (configDir == null) {
                LOG.warning("TextMate Languages Plugin: Could not find NetBeans config directory");
                return;
            }
            LOG.info("TextMate Languages Plugin: Config dir = " + configDir);

            // Target directory for extracted files
            Path targetDir = configDir.resolve("textmate-languages");
            Files.createDirectories(targetDir);

            // Read plugin's JSON descriptor
            String pluginJson = readResourceAsString(RESOURCE_BASE + "textmate-description.json");
            if (pluginJson == null) {
                LOG.severe("TextMate Languages Plugin: Could not read textmate-description.json");
                return;
            }

            // Extract plugin language IDs and save them for uninstall
            Set<String> pluginIds = extractIds(pluginJson);
            savePluginIds(configDir, pluginIds);
            LOG.info("TextMate Languages Plugin: Plugin provides " + pluginIds.size() + " languages");

            // Copy grammar and icon files
            copyLanguageFiles(pluginJson, targetDir);

            // Convert relative paths to absolute paths
            String basePath = targetDir.toString().replace("\\", "/");
            pluginJson = replacePathsInJson(pluginJson, "syntaxGrammar", basePath);
            pluginJson = replacePathsInJson(pluginJson, "icon", basePath);

            // Merge with existing languages
            String mergedJson = mergeLanguages(configDir, pluginJson, pluginIds);

            // Write to client.properties
            writeClientProperties(configDir, mergedJson);
            LOG.info("TextMate Languages Plugin: Installation complete!");

        } catch (Exception e) {
            LOG.log(Level.SEVERE, "TextMate Languages Plugin: Failed to install", e);
        }
    }

    @Override
    public void uninstalled() {
        LOG.info("TextMate Languages Plugin: Uninstalling...");

        try {
            Path configDir = getNetBeansConfigDir();
            if (configDir == null) {
                return;
            }

            // Load plugin language IDs
            Set<String> pluginIds = loadPluginIds(configDir);
            LOG.info("TextMate Languages Plugin: Removing " + pluginIds.size() + " plugin languages");

            // Remove only plugin languages from client.properties
            if (!pluginIds.isEmpty()) {
                removePluginLanguages(configDir, pluginIds);
            }

            // Delete the textmate-languages folder
            Path targetDir = configDir.resolve("textmate-languages");
            if (Files.exists(targetDir)) {
                deleteDirectory(targetDir);
                LOG.info("TextMate Languages Plugin: Deleted " + targetDir);
            }

            // Delete the plugin IDs file
            Path idsFile = configDir.resolve(PLUGIN_IDS_FILE);
            Files.deleteIfExists(idsFile);

            LOG.info("TextMate Languages Plugin: Uninstall complete!");
        } catch (Exception e) {
            LOG.log(Level.WARNING, "TextMate Languages Plugin: Error during uninstall", e);
        }
    }

    private Set<String> extractIds(String json) {
        Set<String> ids = new HashSet<>();
        Pattern pattern = Pattern.compile("\"id\":\\s*\"([^\"]+)\"");
        Matcher matcher = pattern.matcher(json);
        while (matcher.find()) {
            ids.add(matcher.group(1));
        }
        return ids;
    }

    private void savePluginIds(Path configDir, Set<String> ids) throws IOException {
        Path idsFile = configDir.resolve(PLUGIN_IDS_FILE);
        Files.write(idsFile, ids, StandardCharsets.UTF_8);
    }

    private Set<String> loadPluginIds(Path configDir) {
        Set<String> ids = new HashSet<>();
        Path idsFile = configDir.resolve(PLUGIN_IDS_FILE);
        if (Files.exists(idsFile)) {
            try {
                ids.addAll(Files.readAllLines(idsFile, StandardCharsets.UTF_8));
            } catch (IOException e) {
                LOG.log(Level.WARNING, "TextMate Languages Plugin: Could not read plugin IDs", e);
            }
        }
        return ids;
    }

    private void copyLanguageFiles(String json, Path targetDir) throws IOException {
        Set<String> filesToCopy = new HashSet<>();
        filesToCopy.add("textmate-description.json");

        // Extract syntaxGrammar paths
        Pattern grammarPattern = Pattern.compile("\"syntaxGrammar\":\\s*\"([^\"]+)\"");
        Matcher grammarMatcher = grammarPattern.matcher(json);
        while (grammarMatcher.find()) {
            String path = grammarMatcher.group(1);
            if (!path.isEmpty()) {
                filesToCopy.add(path);
            }
        }

        // Extract icon paths
        Pattern iconPattern = Pattern.compile("\"icon\":\\s*\"([^\"]+)\"");
        Matcher iconMatcher = iconPattern.matcher(json);
        while (iconMatcher.find()) {
            String path = iconMatcher.group(1);
            if (!path.isEmpty()) {
                filesToCopy.add(path);
            }
        }

        LOG.info("TextMate Languages Plugin: Copying " + filesToCopy.size() + " files");

        int copied = 0;
        for (String relativePath : filesToCopy) {
            if (copyResource(RESOURCE_BASE + relativePath, targetDir.resolve(relativePath))) {
                copied++;
            }
        }
        LOG.info("TextMate Languages Plugin: Copied " + copied + " files");
    }

    private String mergeLanguages(Path configDir, String pluginJson, Set<String> pluginIds) throws IOException {
        Path propsFile = configDir.resolve("Preferences/org/netbeans/modules/lsp/client.properties");

        // Read existing languages
        String existingJson = null;
        if (Files.exists(propsFile)) {
            for (String line : Files.readAllLines(propsFile, StandardCharsets.UTF_8)) {
                if (line.startsWith("language.descriptions=")) {
                    existingJson = line.substring("language.descriptions=".length());
                    break;
                }
            }
        }

        if (existingJson == null || existingJson.trim().isEmpty() || existingJson.trim().equals("[]")) {
            // No existing languages, just return plugin languages
            return pluginJson;
        }

        // Parse existing languages and keep those NOT from our plugin
        List<String> existingEntries = parseJsonArray(existingJson);
        List<String> userEntries = new ArrayList<>();

        for (String entry : existingEntries) {
            String id = extractSingleId(entry);
            if (id != null && !pluginIds.contains(id)) {
                // This is a user-added language, keep it
                userEntries.add(entry);
            }
        }

        // Parse plugin languages
        List<String> pluginEntries = parseJsonArray(pluginJson);

        // Merge: user entries + plugin entries
        List<String> merged = new ArrayList<>();
        merged.addAll(userEntries);
        merged.addAll(pluginEntries);

        LOG.info("TextMate Languages Plugin: Merged " + userEntries.size() + " user languages + " + pluginEntries.size() + " plugin languages");

        // Reconstruct JSON array
        return "[" + String.join(",", merged) + "]";
    }

    private void removePluginLanguages(Path configDir, Set<String> pluginIds) throws IOException {
        Path propsFile = configDir.resolve("Preferences/org/netbeans/modules/lsp/client.properties");
        if (!Files.exists(propsFile)) {
            return;
        }

        List<String> lines = Files.readAllLines(propsFile, StandardCharsets.UTF_8);
        List<String> newLines = new ArrayList<>();

        for (String line : lines) {
            if (line.startsWith("language.descriptions=")) {
                String json = line.substring("language.descriptions=".length());
                List<String> entries = parseJsonArray(json);
                List<String> keepEntries = new ArrayList<>();

                for (String entry : entries) {
                    String id = extractSingleId(entry);
                    if (id == null || !pluginIds.contains(id)) {
                        // Keep user-added languages
                        keepEntries.add(entry);
                    }
                }

                if (!keepEntries.isEmpty()) {
                    newLines.add("language.descriptions=[" + String.join(",", keepEntries) + "]");
                }
                // If no entries left, don't add the line at all
            } else {
                newLines.add(line);
            }
        }

        Files.write(propsFile, newLines, StandardCharsets.UTF_8);
        LOG.info("TextMate Languages Plugin: Kept " + (newLines.size()) + " lines in client.properties");
    }

    private List<String> parseJsonArray(String json) {
        List<String> entries = new ArrayList<>();
        json = json.trim();
        if (!json.startsWith("[") || !json.endsWith("]")) {
            return entries;
        }

        // Remove outer brackets
        json = json.substring(1, json.length() - 1).trim();
        if (json.isEmpty()) {
            return entries;
        }

        // Parse objects by counting braces
        int depth = 0;
        int start = 0;
        for (int i = 0; i < json.length(); i++) {
            char c = json.charAt(i);
            if (c == '{') {
                if (depth == 0) {
                    start = i;
                }
                depth++;
            } else if (c == '}') {
                depth--;
                if (depth == 0) {
                    entries.add(json.substring(start, i + 1));
                }
            }
        }

        return entries;
    }

    private String extractSingleId(String jsonObject) {
        Pattern pattern = Pattern.compile("\"id\":\\s*\"([^\"]+)\"");
        Matcher matcher = pattern.matcher(jsonObject);
        if (matcher.find()) {
            return matcher.group(1);
        }
        return null;
    }

    private String replacePathsInJson(String json, String fieldName, String basePath) {
        Pattern pattern = Pattern.compile("\"" + fieldName + "\":\\s*\"([^\"]+)\"");
        Matcher matcher = pattern.matcher(json);
        StringBuffer result = new StringBuffer();

        while (matcher.find()) {
            String relativePath = matcher.group(1);
            if (!relativePath.isEmpty()) {
                String absolutePath = basePath + "/" + relativePath;
                String replacement = "\"" + fieldName + "\": \"" + absolutePath + "\"";
                matcher.appendReplacement(result, Matcher.quoteReplacement(replacement));
            } else {
                matcher.appendReplacement(result, Matcher.quoteReplacement(matcher.group(0)));
            }
        }
        matcher.appendTail(result);

        return result.toString();
    }

    private Path getNetBeansConfigDir() {
        String userDir = System.getProperty("netbeans.user");
        if (userDir != null && !userDir.isEmpty()) {
            Path configPath = Paths.get(userDir, "config");
            LOG.info("TextMate Languages Plugin: Using netbeans.user config: " + configPath);
            return configPath;
        }
        LOG.warning("TextMate Languages Plugin: netbeans.user property not set");
        return null;
    }

    private void writeClientProperties(Path configDir, String json) throws IOException {
        Path propsFile = configDir.resolve("Preferences/org/netbeans/modules/lsp/client.properties");
        Files.createDirectories(propsFile.getParent());

        // Minify JSON
        String minified = minifyJson(json);

        // Read existing lines, update only language.descriptions
        List<String> lines = new ArrayList<>();
        boolean found = false;
        if (Files.exists(propsFile)) {
            for (String line : Files.readAllLines(propsFile, StandardCharsets.UTF_8)) {
                if (line.startsWith("language.descriptions=")) {
                    lines.add("language.descriptions=" + minified);
                    found = true;
                } else {
                    lines.add(line);
                }
            }
        }
        if (!found) {
            lines.add("language.descriptions=" + minified);
        }

        Files.write(propsFile, lines, StandardCharsets.UTF_8);
        LOG.info("TextMate Languages Plugin: client.properties updated");
    }

    private String minifyJson(String json) {
        String minified = json.replace("\r\n", "").replace("\n", "").replace("\r", "");

        StringBuilder sb = new StringBuilder();
        boolean inString = false;
        for (int i = 0; i < minified.length(); i++) {
            char c = minified.charAt(i);
            if (c == '"' && (i == 0 || minified.charAt(i - 1) != '\\')) {
                inString = !inString;
            }
            if (!inString && (c == ' ' || c == '\t')) {
                continue;
            }
            sb.append(c);
        }
        return sb.toString();
    }

    private String readResourceAsString(String resourcePath) {
        try (InputStream is = getClass().getClassLoader().getResourceAsStream(resourcePath)) {
            if (is == null) {
                LOG.warning("TextMate Languages Plugin: Resource not found: " + resourcePath);
                return null;
            }
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int len;
            while ((len = is.read(buffer)) != -1) {
                baos.write(buffer, 0, len);
            }
            return baos.toString(StandardCharsets.UTF_8.name());
        } catch (IOException e) {
            LOG.log(Level.WARNING, "TextMate Languages Plugin: Error reading resource: " + resourcePath, e);
            return null;
        }
    }

    private boolean copyResource(String resourcePath, Path targetPath) {
        try (InputStream is = getClass().getClassLoader().getResourceAsStream(resourcePath)) {
            if (is == null) {
                LOG.fine("TextMate Languages Plugin: Resource not found: " + resourcePath);
                return false;
            }
            Files.createDirectories(targetPath.getParent());
            Files.copy(is, targetPath, StandardCopyOption.REPLACE_EXISTING);
            return true;
        } catch (IOException e) {
            LOG.log(Level.WARNING, "TextMate Languages Plugin: Error copying: " + resourcePath, e);
            return false;
        }
    }

    private void deleteDirectory(Path dir) throws IOException {
        if (Files.exists(dir)) {
            Files.walk(dir)
                .sorted(Comparator.reverseOrder())
                .forEach(path -> {
                    try {
                        Files.delete(path);
                    } catch (IOException e) {
                        LOG.log(Level.WARNING, "TextMate Languages Plugin: Could not delete: " + path, e);
                    }
                });
        }
    }
}
