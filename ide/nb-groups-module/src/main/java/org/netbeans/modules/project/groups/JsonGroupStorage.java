package org.netbeans.modules.project.groups;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
import org.openide.modules.Places;

public final class JsonGroupStorage {

    private static final String GROUPS_FILE = "project-groups.json";
    private static JsonGroupStorage instance;
    private Map<String, List<String>> groups = new LinkedHashMap<>();

    private JsonGroupStorage() {
        load();
    }

    public static synchronized JsonGroupStorage getInstance() {
        if (instance == null) {
            instance = new JsonGroupStorage();
        }
        return instance;
    }

    private File getStorageFile() {
        File userDir = Places.getUserDirectory();
        if (userDir == null) {
            userDir = new File(System.getProperty("user.home"), ".netbeans-groups");
            userDir.mkdirs();
        }
        return new File(userDir, GROUPS_FILE);
    }

    private synchronized void load() {
        File file = getStorageFile();
        if (!file.exists()) {
            groups = new LinkedHashMap<>();
            return;
        }

        try {
            String json = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
            groups = parseJson(json);
        } catch (IOException e) {
            e.printStackTrace();
            groups = new LinkedHashMap<>();
        }
    }

    private synchronized void save() {
        try {
            File file = getStorageFile();
            file.getParentFile().mkdirs();
            String json = toJson(groups);
            Files.write(file.toPath(), json.getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private String toJson(Map<String, List<String>> data) {
        StringBuilder sb = new StringBuilder();
        sb.append("{\n");
        int i = 0;
        for (Map.Entry<String, List<String>> entry : data.entrySet()) {
            if (i > 0) sb.append(",\n");
            sb.append("  \"").append(escape(entry.getKey())).append("\": [\n");
            List<String> projects = entry.getValue();
            for (int j = 0; j < projects.size(); j++) {
                if (j > 0) sb.append(",\n");
                sb.append("    \"").append(escape(projects.get(j))).append("\"");
            }
            sb.append("\n  ]");
            i++;
        }
        sb.append("\n}");
        return sb.toString();
    }

    private Map<String, List<String>> parseJson(String json) {
        Map<String, List<String>> result = new LinkedHashMap<>();
        json = json.trim();
        if (!json.startsWith("{") || !json.endsWith("}")) {
            return result;
        }

        json = json.substring(1, json.length() - 1).trim();
        if (json.isEmpty()) {
            return result;
        }

        String[] parts = json.split("\n");
        String currentKey = null;
        List<String> currentList = new ArrayList<>();

        for (String line : parts) {
            line = line.trim();
            if (line.isEmpty() || line.equals(",")) continue;

            if (line.contains("\":")) {
                // Save previous group
                if (currentKey != null) {
                    result.put(currentKey, new ArrayList<>(currentList));
                }
                currentList.clear();

                // Extract key
                int colonPos = line.indexOf("\":");
                currentKey = unescape(line.substring(1, colonPos));
            } else if (line.startsWith("\"") && line.contains("\"")) {
                // Extract project path
                String cleaned = line.replaceAll(",$", "").trim();
                if (cleaned.startsWith("\"") && cleaned.endsWith("\"")) {
                    String path = unescape(cleaned.substring(1, cleaned.length() - 1));
                    currentList.add(path);
                }
            }
        }

        // Save last group
        if (currentKey != null) {
            result.put(currentKey, currentList);
        }

        return result;
    }

    private String escape(String s) {
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private String unescape(String s) {
        return s.replace("\\\"", "\"").replace("\\\\", "\\");
    }

    public synchronized List<String> listGroups() {
        return new ArrayList<>(groups.keySet());
    }

    public synchronized void addGroup(String name) {
        if (name == null || name.isBlank()) {
            return;
        }
        String n = name.trim();
        if (!groups.containsKey(n)) {
            groups.put(n, new ArrayList<>());
            save();
        }
    }

    public synchronized void deleteGroup(String name) {
        if (name == null) {
            return;
        }
        groups.remove(name);
        save();
    }

    public synchronized Map<String, List<Path>> loadAll() {
        Map<String, List<Path>> map = new LinkedHashMap<>();
        for (Map.Entry<String, List<String>> entry : groups.entrySet()) {
            List<Path> paths = new ArrayList<>();
            for (String s : entry.getValue()) {
                try {
                    paths.add(Paths.get(s));
                } catch (Exception ignore) {
                }
            }
            map.put(entry.getKey(), paths);
        }
        return map;
    }

    public synchronized List<Path> getProjects(String group) {
        List<String> paths = groups.get(group);
        List<Path> result = new ArrayList<>();
        if (paths == null) {
            return result;
        }
        for (String s : paths) {
            try {
                result.add(Paths.get(s));
            } catch (Exception ignore) {
            }
        }
        return result;
    }

    public synchronized void addProject(String group, Path dir) {
        if (group == null || dir == null) {
            return;
        }
        if (!groups.containsKey(group)) {
            groups.put(group, new ArrayList<>());
        }
        List<String> projects = groups.get(group);
        String pathStr = dir.toAbsolutePath().toString();
        if (!projects.contains(pathStr)) {
            projects.add(pathStr);
            save();
        }
    }

    public synchronized void removeProject(String group, Path dir) {
        if (group == null || dir == null) {
            return;
        }
        List<String> projects = groups.get(group);
        if (projects != null) {
            projects.remove(dir.toAbsolutePath().toString());
            save();
        }
    }
}
