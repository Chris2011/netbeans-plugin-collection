package io.github.chris2011.netbeans.plugins.nbpio.cli;

import io.github.chris2011.netbeans.common.utils.FileUtils;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import org.openide.util.NbBundle.Messages;
import org.openide.util.NbPreferences;
import org.openide.util.Utilities;

/** The PlatformIO command: where it is and how to ask it something. Not for the event thread. */
@Messages({
    "ERR_NoCli=PlatformIO was not found. Set its command in Tools > Options > PlatformIO.",
    "# {0} - exit code",
    "ERR_Exit=PlatformIO ended with code {0}"
})
public final class PlatformIoCli {

    private static final String KEY = "cli";

    private PlatformIoCli() {
    }

    /** What the user set in the options, empty: search for it. */
    public static String configured() {
        return NbPreferences.forModule(PlatformIoCli.class).get(KEY, "");
    }

    public static void configure(String path) {
        NbPreferences.forModule(PlatformIoCli.class).put(KEY, path);
    }

    /** The command to use. */
    public static String path() throws IOException {
        String path = configured().isEmpty() ? detect() : configured();
        if (path.isEmpty()) {
            throw new IOException(Bundle.ERR_NoCli());
        }
        return path;
    }

    /** Searches where the installers of PlatformIO put it, then the PATH. Empty when it is not there. */
    public static String detect() {
        boolean windows = Utilities.isWindows();
        Path penv = Path.of(System.getProperty("user.home"), ".platformio", "penv");
        Path installed = windows ? penv.resolve("Scripts").resolve("pio.exe") : penv.resolve("bin").resolve("pio");
        if (Files.isRegularFile(installed)) {
            return installed.toString();
        }
        List<String> onPath = windows ? FileUtils.findFileOnUsersPath("pio.exe", "platformio.exe")
                : FileUtils.findFileOnUsersPath("pio", "platformio");
        return onPath.isEmpty() ? "" : onPath.get(0);
    }

    /** Runs the command and returns what it prints. */
    public static String run(String... arguments) throws IOException {
        return runCommand(path(), arguments);
    }

    /** For example "PlatformIO Core, version 6.1.10". */
    public static String version(String path) throws IOException {
        return runCommand(path, "--version").strip();
    }

    private static String runCommand(String path, String... arguments) throws IOException {
        List<String> command = new ArrayList<>(List.of(path));
        command.addAll(List.of(arguments));
        ProcessBuilder builder = new ProcessBuilder(command).directory(new File(System.getProperty("user.home")));
        builder.environment().put("PYTHONIOENCODING", "utf-8"); // or Windows uses the code page of the console
        Process process = builder.start();
        process.getOutputStream().close(); // no questions
        try (InputStream out = process.getInputStream(); InputStream err = process.getErrorStream()) {
            CompletableFuture<String> errors = CompletableFuture.supplyAsync(() -> read(err));
            String output = read(out);
            String message = errors.join().strip();
            int exit = process.waitFor();
            if (exit != 0) {
                throw new IOException(message.isEmpty() ? Bundle.ERR_Exit(exit) : message);
            }
            return output;
        } catch (InterruptedException ex) {
            process.destroy();
            Thread.currentThread().interrupt();
            throw new IOException(ex);
        }
    }

    private static String read(InputStream in) {
        try {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }
}
