package io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.ui.options;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.openide.util.NbBundle.Messages;

/** The line below a program in the options. Starts programs, so not for the event thread. */
@Messages({
    "# {0} - version",
    "LBL_Version=Version {0}",
    "LBL_NoVersion=This file does not tell its version.",
    "LBL_FileMissing=There is no such file.",
    "# {0} - path",
    "LBL_Found=Used: {0}"
})
final class ProgramStatus {

    private static final Logger LOG = Logger.getLogger(ProgramStatus.class.getName());

    private ProgramStatus() {
    }

    /** @param path of the options, empty when {@code found} looks for it */
    static String of(String path, Supplier<File> found, String missing) {
        if (!path.isEmpty()) {
            return new File(path).isFile() ? " " : Bundle.LBL_FileMissing();
        }
        File file = found.get();
        return file == null ? missing : Bundle.LBL_Found(file);
    }

    /** What the CLI says about itself. */
    static String version(String cli) {
        if (cli.isEmpty()) {
            return " ";
        }
        if (!new File(cli).isFile()) {
            return Bundle.LBL_FileMissing();
        }
        try {
            Process process = new ProcessBuilder(cli, "--version").redirectError(ProcessBuilder.Redirect.DISCARD).start();
            process.getOutputStream().close();
            if (!process.waitFor(5, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                return Bundle.LBL_NoVersion();
            }
            String version = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8).trim();
            return process.exitValue() == 0 && !version.isEmpty() ? Bundle.LBL_Version(version) : Bundle.LBL_NoVersion();
        } catch (IOException ex) {
            LOG.log(Level.FINE, cli, ex);
            return Bundle.LBL_NoVersion();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return " ";
        }
    }
}
