package io.github.chris2011.netbeans.plugins.android.sdk;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.openide.util.NbPreferences;

/** The Android SDK of this computer: the one of the options, or the one that Android Studio uses. */
public record AndroidSdk(File folder) {

    private static final String KEY = "sdk";

    /** @return null when there is none */
    public static AndroidSdk find() {
        return find(chosen(), System.getenv(), new File(System.getProperty("user.home")));
    }

    static AndroidSdk find(String chosen, Map<String, String> environment, File home) {
        List<File> places = new ArrayList<>();
        Stream.of(chosen, environment.get("ANDROID_HOME"), environment.get("ANDROID_SDK_ROOT"))
                .filter(path -> path != null && !path.isBlank()).map(File::new).forEach(places::add);
        if (environment.get("LOCALAPPDATA") != null) {
            places.add(new File(environment.get("LOCALAPPDATA"), "Android/Sdk"));
        }
        places.add(new File(home, "Library/Android/sdk"));
        places.add(new File(home, "Android/Sdk"));
        return places.stream().filter(AndroidSdk::isSdk).findFirst().map(AndroidSdk::new).orElse(null);
    }

    public static boolean isSdk(File folder) {
        return new File(folder, "platform-tools").isDirectory() || new File(folder, "emulator").isDirectory();
    }

    static String chosen() {
        return NbPreferences.forModule(AndroidSdk.class).get(KEY, "");
    }

    static void choose(String path) {
        NbPreferences.forModule(AndroidSdk.class).put(KEY, path);
    }

    public File adb() {
        return new File(folder, "platform-tools/adb" + executable(".exe"));
    }

    public File emulator() {
        return new File(folder, "emulator/emulator" + executable(".exe"));
    }

    /** @return null without the command-line tools */
    public File avdManager() {
        File[] versions = new File(folder, "cmdline-tools").listFiles();
        return versions == null ? null : Arrays.stream(versions).sorted(Collections.reverseOrder()) // "latest" before numbers
                .map(version -> new File(version, "bin/avdmanager" + executable(".bat"))).filter(File::isFile).findFirst().orElse(null);
    }

    /** Installed systems for emulators, as avdmanager names them: system-images;android-35;google_apis;x86_64 */
    public List<String> systemImages() {
        List<String> images = new ArrayList<>();
        for (File platform : folders(new File(folder, "system-images"))) {
            for (File tag : folders(platform)) {
                for (File processor : folders(tag)) {
                    images.add(String.join(";", "system-images", platform.getName(), tag.getName(), processor.getName()));
                }
            }
        }
        images.sort(Collections.reverseOrder());
        return images;
    }

    private static File[] folders(File parent) {
        File[] folders = parent.listFiles(File::isDirectory);
        return folders == null ? new File[0] : folders;
    }

    private static String executable(String windowsExtension) {
        return File.separatorChar == '\\' ? windowsExtension : "";
    }
}
