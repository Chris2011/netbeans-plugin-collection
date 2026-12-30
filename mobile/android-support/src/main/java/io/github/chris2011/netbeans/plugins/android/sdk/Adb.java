package io.github.chris2011.netbeans.plugins.android.sdk;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** The Android Debug Bridge, which talks to devices and emulators. */
public record Adb(File executable) {

    private static final int QUERY_SECONDS = 20;
    private static final Pattern DEVICE = Pattern.compile("(\\S+)\\s+(device|offline|unauthorized|recovery|sideload|bootloader)\\b(.*)");
    private static final Pattern MODEL = Pattern.compile("\\bmodel:(\\S+)");

    /** @param state "device" when it can be used */
    public record Device(String serial, String state, String model) {

        public boolean isEmulator() {
            return serial.startsWith("emulator-");
        }

        public boolean isReady() {
            return state.equals("device");
        }
    }

    public List<Device> devices() throws IOException {
        return parseDevices(query("devices", "-l"));
    }

    static List<Device> parseDevices(String output) {
        List<Device> devices = new ArrayList<>();
        for (String line : output.split("\\R")) {
            Matcher device = DEVICE.matcher(line);
            if (device.matches()) {
                Matcher model = MODEL.matcher(device.group(3));
                devices.add(new Device(device.group(1), device.group(2), model.find() ? model.group(1).replace('_', ' ') : device.group(1)));
            }
        }
        return devices;
    }

    public String shell(String serial, String command) throws IOException {
        return query("-s", serial, "shell", command);
    }

    private String query(String... arguments) throws IOException {
        return SdkCommand.run(QUERY_SECONDS, command(arguments));
    }

    /** For copying, which takes as long as it takes. */
    public String copy(String... arguments) throws IOException {
        return SdkCommand.run(0, command(arguments));
    }

    public List<String> command(String... arguments) {
        List<String> command = new ArrayList<>();
        command.add(executable.getPath());
        command.addAll(Arrays.asList(arguments));
        return command;
    }

    /** The name of the virtual device that runs in this emulator. */
    public String avdName(String serial) throws IOException {
        return query("-s", serial, "emu", "avd", "name").strip().split("\\R")[0];
    }

    public void stopEmulator(String serial) throws IOException {
        query("-s", serial, "emu", "kill");
    }

    /** Quotes a text for the shell of the device. */
    public static String quote(String text) {
        return "'" + text.replace("'", "'\\''") + "'";
    }
}
