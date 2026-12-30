package io.github.chris2011.netbeans.plugins.nbpio.examples;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/** An example of the Arduino IDE. {@code files}: name and content, the sketch and its headers. */
public record ArduinoExample(String category, String name, Map<String, byte[]> files) {

    private static final Pattern INCLUDE = Pattern.compile("(?m)^\\s*#include\\s*[<\"](\\w+)\\.h[>\"]");
    /** Libraries the Arduino IDE has on board, but PlatformIO has to install. */
    private static final Map<String, String> LIBRARIES = Map.of(
            "CapacitiveSensor", "paulstoffregen/CapacitiveSensor",
            "Keyboard", "arduino-libraries/Keyboard",
            "LiquidCrystal", "arduino-libraries/LiquidCrystal",
            "Mouse", "arduino-libraries/Mouse",
            "Servo", "arduino-libraries/Servo");

    /** What belongs into {@code lib_deps} of the project. */
    public List<String> libraries() {
        String sketch = new String(files.get(name + ".ino"), StandardCharsets.UTF_8);
        return INCLUDE.matcher(sketch).results().map(m -> LIBRARIES.get(m.group(1)))
                .filter(library -> library != null).distinct().sorted().toList();
    }

    @Override
    public String toString() {
        return category + " / " + name;
    }
}
