package io.github.chris2011.netbeans.plugins.android.devices;

import io.github.chris2011.netbeans.plugins.android.sdk.AndroidSdk;
import io.github.chris2011.netbeans.plugins.android.sdk.SdkCommand;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

/** The virtual devices (AVDs) of the emulator. */
final class Emulators {

    private static final int QUERY_SECONDS = 60;
    private static final int FAILS_WITHIN_SECONDS = 8;

    private Emulators() {
    }

    /** Reads the folder instead of asking the emulator, which takes much longer. */
    static List<String> names() {
        String home = Stream.of(System.getenv("ANDROID_AVD_HOME"), under(System.getenv("ANDROID_USER_HOME"), "avd"))
                .filter(path -> path != null && !path.isBlank()).findFirst()
                .orElse(under(System.getProperty("user.home"), ".android/avd"));
        String[] files = new File(home).list((folder, name) -> name.endsWith(".ini"));
        return files == null ? List.of() : Stream.of(files).map(name -> name.substring(0, name.length() - ".ini".length())).sorted().toList();
    }

    private static String under(String folder, String name) {
        return folder == null ? null : folder + "/" + name;
    }

    /**
     * Starts an emulator, which goes on when the IDE is closed.
     *
     * @throws IOException with its output when it ends at once
     */
    static void start(AndroidSdk sdk, String name, List<String> options) throws IOException {
        List<String> command = new ArrayList<>(List.of(sdk.emulator().getPath(), "-avd", name));
        command.addAll(options);
        File log = File.createTempFile("android-emulator", ".log");
        log.deleteOnExit();
        Process process = new ProcessBuilder(command).redirectErrorStream(true).redirectOutput(log).start();
        try {
            if (process.waitFor(FAILS_WITHIN_SECONDS, TimeUnit.SECONDS) && process.exitValue() != 0) {
                throw new IOException(Files.readString(log.toPath()).strip());
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
    }

    /** Names of the devices whose size and buttons a new emulator can take over, such as pixel_8. */
    static List<String> profiles(AndroidSdk sdk) throws IOException {
        return SdkCommand.run(QUERY_SECONDS, List.of(sdk.avdManager().getPath(), "list", "device", "-c")).lines()
                .map(String::strip).filter(line -> line.matches("[\\w.()-]+( [\\w.()\"-]+)*")).toList();
    }

    static void create(AndroidSdk sdk, String name, String systemImage, String profile) throws IOException {
        SdkCommand.run(QUERY_SECONDS, List.of(sdk.avdManager().getPath(), "create", "avd", "-n", name, "-k", systemImage, "-d", profile));
    }
}
