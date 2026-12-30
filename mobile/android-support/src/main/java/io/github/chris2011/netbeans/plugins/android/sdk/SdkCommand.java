package io.github.chris2011.netbeans.plugins.android.sdk;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import org.openide.util.RequestProcessor;

/** Runs a tool of the SDK and waits for it. Never on the event thread. */
public final class SdkCommand {

    private static final RequestProcessor TIMEOUTS = new RequestProcessor("Android SDK timeouts", 1);

    private SdkCommand() {
    }

    /**
     * @param seconds after which the tool is stopped, 0 for never
     * @return what it printed
     * @throws IOException with the output, when the tool fails
     */
    public static String run(int seconds, List<String> command) throws IOException {
        ProcessBuilder builder = new ProcessBuilder(command).redirectErrorStream(true);
        builder.environment().putIfAbsent("JAVA_HOME", System.getProperty("java.home")); // avdmanager needs one
        Process process = builder.start();
        ScheduledFuture<?> timeout = seconds == 0 ? null : TIMEOUTS.schedule(() -> {
            process.descendants().forEach(ProcessHandle::destroyForcibly);
            process.destroyForcibly();
        }, seconds, TimeUnit.SECONDS);
        try {
            process.getOutputStream().close();
            String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            if (process.waitFor() != 0) {
                throw new IOException(output.isBlank() ? "Exit code " + process.exitValue() : output.strip());
            }
            return output;
        } catch (InterruptedException ex) {
            process.destroyForcibly();
            Thread.currentThread().interrupt();
            throw new IOException(ex);
        } finally {
            if (timeout != null) {
                timeout.cancel(false);
            }
        }
    }

    /** Writes the output, which can be any bytes, into a file. */
    public static void runInto(File target, List<String> command) throws IOException {
        Process process = new ProcessBuilder(command).redirectOutput(target).start();
        String error = new String(process.getErrorStream().readAllBytes(), StandardCharsets.UTF_8);
        try {
            if (process.waitFor() != 0) {
                throw new IOException(error.isBlank() ? "Exit code " + process.exitValue() : error.strip());
            }
        } catch (InterruptedException ex) {
            process.destroyForcibly();
            Thread.currentThread().interrupt();
            throw new IOException(ex);
        }
    }
}
