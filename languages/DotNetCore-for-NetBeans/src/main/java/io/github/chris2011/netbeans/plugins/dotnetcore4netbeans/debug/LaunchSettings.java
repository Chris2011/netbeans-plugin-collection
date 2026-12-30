package io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.debug;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.TreeMap;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONException;
import org.json.JSONObject;

/** The environment that {@code dotnet run} takes from Properties/launchSettings.json: the debugger does not read it. */
final class LaunchSettings {

    private LaunchSettings() {
    }

    static Map<String, String> environment(Path projectFolder) {
        Path file = projectFolder.resolve("Properties/launchSettings.json");
        try {
            return Files.isRegularFile(file) ? parse(Files.readString(file)) : Map.of();
        } catch (IOException | JSONException ex) {
            Logger.getLogger(LaunchSettings.class.getName()).log(Level.INFO, file.toString(), ex);
            return Map.of();
        }
    }

    /** The first profile by name that starts the project itself; the JSON library does not keep the order. */
    static Map<String, String> parse(String json) {
        Map<String, String> result = new TreeMap<>();
        JSONObject profiles = new JSONObject(json.startsWith("\ufeff") ? json.substring(1) : json).optJSONObject("profiles");
        if (profiles == null) {
            return result;
        }
        profiles.keySet().stream().sorted().map(profiles::optJSONObject)
                .filter(p -> p != null && "Project".equals(p.optString("commandName"))).findFirst().ifPresent(profile -> {
            if (!profile.optString("applicationUrl").isEmpty()) {
                result.put("ASPNETCORE_URLS", profile.getString("applicationUrl"));
            }
            JSONObject variables = profile.optJSONObject("environmentVariables");
            if (variables != null) {
                variables.keySet().forEach(name -> result.put(name, variables.optString(name)));
            }
        });
        return result;
    }
}
