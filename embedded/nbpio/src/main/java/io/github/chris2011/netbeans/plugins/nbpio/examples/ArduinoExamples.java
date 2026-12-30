package io.github.chris2011.netbeans.plugins.nbpio.examples;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import org.openide.filesystems.MIMEResolver;
import org.openide.util.NbBundle.Messages;

/**
 * The built-in examples of the Arduino IDE: arduino-examples.zip holds the sketches and headers of
 * github.com/arduino/arduino-examples (CC0), commit 50b66a3ce1e4e5e69cd96d3af5ca41a3383b311a.
 */
@Messages("LBL_Ino=Arduino Sketches")
@MIMEResolver.ExtensionRegistration(displayName = "#LBL_Ino", mimeType = "text/X-c++", extension = "ino")
public final class ArduinoExamples {

    private ArduinoExamples() {
    }

    /** All examples, in the order of the Arduino IDE. */
    public static List<ArduinoExample> all() throws IOException {
        Map<String, Map<String, byte[]>> folders = new TreeMap<>();
        try (InputStream in = ArduinoExamples.class.getResourceAsStream("arduino-examples.zip");
                ZipInputStream zip = new ZipInputStream(in)) {
            for (ZipEntry entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                int slash = entry.getName().lastIndexOf('/');
                if (slash > 0) {
                    folders.computeIfAbsent(entry.getName().substring(0, slash), f -> new LinkedHashMap<>())
                            .put(entry.getName().substring(slash + 1), zip.readAllBytes());
                }
            }
        }
        List<ArduinoExample> examples = new ArrayList<>();
        folders.forEach((folder, files) -> {
            String category = folder.substring(0, folder.indexOf('/'));
            files.keySet().stream().filter(f -> f.endsWith(".ino"))
                    .forEach(f -> examples.add(new ArduinoExample(category, f.replace(".ino", ""), files)));
        });
        return examples;
    }
}
