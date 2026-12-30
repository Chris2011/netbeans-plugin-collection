package io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.nuget;

import io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.executables.DotnetSdk;
import io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.project.ProjectDependencyParser;
import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.openide.filesystems.FileObject;
import org.openide.filesystems.FileUtil;

/** Asks the .NET CLI about NuGet packages. Slow, not for the event thread. It uses the package sources of the user. */
final class NuGetCli {

    private NuGetCli() {
    }

    /** @param folder of the project: a nuget.config there names more sources */
    static List<NuGetPackage> search(File folder, String text, boolean prerelease) {
        List<String> command = new ArrayList<>(List.of("package", "search", text, "--take", "50", "--format", "json",
                "--verbosity", "detailed"));
        if (prerelease) {
            command.add("--prerelease");
        }
        return parseSearch(json(folder, command));
    }

    /** All versions, the newest first. */
    static List<String> versions(File folder, String id, boolean prerelease) {
        List<String> command = new ArrayList<>(List.of("package", "search", id, "--exact-match", "--format", "json"));
        if (prerelease) {
            command.add("--prerelease");
        }
        return parseVersions(json(folder, command));
    }

    static List<NuGetPackage> installed(FileObject project) {
        return ProjectDependencyParser.parseDependencies(project).getPackageReferences().stream()
                .map(p -> NuGetPackage.installed(p.getName(), p.getVersion())).toList();
    }

    /** The packages of the project with a newer version. */
    static List<NuGetPackage> outdated(FileObject project, boolean prerelease) {
        File file = FileUtil.toFile(project);
        DotnetSdk.run(file.getParentFile(), List.of("restore", file.getPath())); // the CLI reads what restore wrote
        List<String> command = new ArrayList<>(List.of("list", file.getPath(), "package", "--outdated", "--format", "json"));
        if (prerelease) {
            command.add("--include-prerelease");
        }
        return parseOutdated(json(file.getParentFile(), command));
    }

    /** One entry for each package, though several projects have it. */
    static List<NuGetPackage> merge(List<FileObject> projects, Function<FileObject, List<NuGetPackage>> source, String text) {
        Map<String, NuGetPackage> result = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (FileObject project : projects) {
            source.apply(project).stream().filter(p -> p.id().toLowerCase().contains(text.toLowerCase()))
                    .forEach(p -> result.putIfAbsent(p.id(), p));
        }
        return List.copyOf(result.values());
    }

    /** The version of the package in each project that has it. */
    static Map<FileObject, String> versionsIn(List<FileObject> projects, String id) {
        Map<FileObject, String> result = new HashMap<>();
        for (FileObject project : projects) {
            installed(project).stream().filter(p -> p.id().equalsIgnoreCase(id)).findFirst()
                    .ifPresent(p -> result.put(project, p.installed() == null ? "" : p.installed()));
        }
        return result;
    }

    private static String json(File folder, List<String> command) {
        String output = String.join("\n", DotnetSdk.run(folder, command));
        int start = output.indexOf('{');
        if (start < 0) {
            throw new IllegalStateException(output.isBlank() ? String.join(" ", command) : output);
        }
        return output.substring(start); // warnings may stand above it
    }

    static List<NuGetPackage> parseSearch(String json) {
        Map<String, NuGetPackage> result = new LinkedHashMap<>(); // several sources may have the same package
        for (JSONObject p : packages(json)) {
            result.putIfAbsent(p.getString("id").toLowerCase(), new NuGetPackage(p.getString("id"), null,
                    p.optString("latestVersion", null), p.optString("description"), p.optString("owners"),
                    p.optLong("totalDownloads")));
        }
        return List.copyOf(result.values());
    }

    static List<String> parseVersions(String json) {
        List<String> result = new ArrayList<>(packages(json).stream().map(p -> p.getString("version")).distinct().toList());
        Collections.reverse(result); // the CLI starts with the oldest
        return result;
    }

    private static List<JSONObject> packages(String json) {
        List<JSONObject> result = new ArrayList<>();
        JSONObject answer = parse(json);
        for (JSONObject source : objects(answer, "searchResult")) {
            result.addAll(objects(source, "packages"));
        }
        if (result.isEmpty()) {
            failOnProblem(answer);
        }
        return result;
    }

    static List<NuGetPackage> parseOutdated(String json) {
        Map<String, NuGetPackage> result = new LinkedHashMap<>(); // once for each target framework
        JSONObject answer = parse(json);
        failOnProblem(answer);
        for (JSONObject project : objects(answer, "projects")) {
            for (JSONObject framework : objects(project, "frameworks")) {
                for (JSONObject p : objects(framework, "topLevelPackages")) {
                    result.putIfAbsent(p.getString("id"), new NuGetPackage(p.getString("id"), p.optString("resolvedVersion"),
                            p.optString("latestVersion"), "", "", 0));
                }
            }
        }
        return result.values().stream().sorted(Comparator.comparing(NuGetPackage::id, String.CASE_INSENSITIVE_ORDER)).toList();
    }

    private static JSONObject parse(String json) {
        try {
            return new JSONObject(json);
        } catch (JSONException ex) {
            throw new IllegalStateException(json, ex);
        }
    }

    private static void failOnProblem(JSONObject answer) {
        for (JSONObject problem : objects(answer, "problems")) {
            if (!"warning".equalsIgnoreCase(problem.optString("level"))) {
                throw new IllegalStateException(problem.optString("text"));
            }
        }
    }

    private static List<JSONObject> objects(JSONObject parent, String name) {
        List<JSONObject> result = new ArrayList<>();
        JSONArray array = parent.optJSONArray(name);
        for (int i = 0; array != null && i < array.length(); i++) {
            JSONObject entry = array.optJSONObject(i);
            if (entry != null) {
                result.add(entry);
            }
        }
        return result;
    }
}
