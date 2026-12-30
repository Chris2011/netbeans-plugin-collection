package io.github.chris2011.netbeans.plugins.android.layout;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.stream.Stream;

/**
 * The part of a project that a layout belongs to.
 *
 * @param folder with the build script, null outside of a Gradle project
 * @param theme of the app, null when its manifest names none
 */
record AndroidModule(File folder, List<String> resFolders, String theme) {

    static AndroidModule of(File layout) {
        File res = layout.getParentFile().getParentFile();
        File folder = res;
        while (folder != null && !new File(folder, "build.gradle").isFile() && !new File(folder, "build.gradle.kts").isFile()) {
            folder = folder.getParentFile();
        }
        File main = folder == null ? null : new File(folder, "src/main/res");
        List<String> resFolders = Stream.of(main, res).filter(candidate -> candidate != null && candidate.isDirectory())
                .map(File::getPath).distinct().toList();
        File manifest = folder == null ? new File(res.getParentFile(), "AndroidManifest.xml") : new File(folder, "src/main/AndroidManifest.xml");
        return new AndroidModule(folder, resFolders, theme(manifest));
    }

    private static String theme(File manifest) {
        try {
            return new LayoutXml(Files.readString(manifest.toPath(), StandardCharsets.UTF_8)).elements().stream()
                    .filter(element -> element.name.equals("application")).map(element -> element.attribute("android:theme"))
                    .filter(theme -> theme != null).map(theme -> theme.replace("@style/", "").replace("@android:style/", "android:")).findFirst().orElse(null);
        } catch (IOException ex) {
            return null; // a library may have none
        }
    }
}
