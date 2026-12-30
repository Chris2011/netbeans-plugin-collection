package io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.debug;

import io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.cli.DotnetRun;
import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutionException;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Stream;
import org.netbeans.modules.lsp.client.debugger.api.DAPConfiguration;
import org.openide.DialogDisplayer;
import org.openide.NotifyDescriptor;
import org.openide.util.BaseUtilities;
import org.openide.util.NbBundle.Messages;
import org.openide.util.RequestProcessor;

/** Builds a project and starts it in the debugger of NetBeans. */
@Messages({
    "# {0} - project",
    "MSG_NothingToDebug=The build of {0} left no program for .NET. Projects for .NET Framework cannot be debugged here."
})
public final class DotnetDebugger {

    private static final Logger LOG = Logger.getLogger(DotnetDebugger.class.getName());
    private static final RequestProcessor RP = new RequestProcessor(DotnetDebugger.class.getName(), 4);
    private static final String CONFIG = ".runtimeconfig.json";

    private DotnetDebugger() {
    }

    /** @param build the arguments for the .NET CLI that build the project for debugging */
    public static void start(File project, String title, List<String> build) {
        File debugger = NetCoreDbg.find();
        if (debugger == null) {
            NetCoreDbg.offer(() -> start(project, title, build));
            return;
        }
        RP.post(() -> {
            try {
                Integer exit = DotnetRun.start(title, project.getParentFile(), build).get();
                if (exit != null && exit == 0) { // the Output window shows why it failed
                    debug(debugger, project);
                }
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            } catch (CancellationException ex) {
                // stopped by the user
            } catch (ExecutionException | IOException ex) {
                LOG.log(Level.WARNING, null, ex);
            }
        });
    }

    private static void debug(File debugger, File project) throws IOException {
        String name = project.getName().replaceFirst("\\.[^.]+$", "");
        Path folder = project.getParentFile().toPath();
        Path program = program(folder, name);
        if (program == null) {
            DialogDisplayer.getDefault().notifyLater(new NotifyDescriptor.Message(Bundle.MSG_NothingToDebug(name)));
            return;
        }
        Process process = new ProcessBuilder(debugger.getPath(), "--interpreter=vscode").directory(project.getParentFile())
                .redirectError(ProcessBuilder.Redirect.DISCARD).start();
        OutputStream out = BaseUtilities.isWindows() ? new WindowsPaths(process.getOutputStream()) : process.getOutputStream();
        DAPConfiguration.create(process.getInputStream(), out).setSessionName(name)
                .addConfiguration(configuration(program, folder)).launch();
    }

    static Map<String, Object> configuration(Path program, Path folder) {
        return Map.of("type", "coreclr", "request", "launch", "program", program.toString(), "args", List.of(),
                "cwd", folder.toString(), "env", LaunchSettings.environment(folder), "stopAtEntry", false, "justMyCode", true);
    }

    /**
     * The dll of the last build: each program has a file that names its runtime.
     * shortcut: only looks below bin/Debug, ask MSBuild for TargetPath when the output folder is set elsewhere.
     */
    static Path program(Path folder, String name) throws IOException {
        Path bin = folder.resolve("bin/Debug");
        if (!Files.isDirectory(bin)) {
            return null;
        }
        try (Stream<Path> files = Files.walk(bin)) {
            return files.filter(f -> f.toString().endsWith(CONFIG))
                    .map(f -> f.resolveSibling(f.getFileName().toString().replace(CONFIG, ".dll"))).filter(Files::isRegularFile)
                    .max(Comparator.comparing((Path f) -> f.getFileName().toString().equals(name + ".dll"))
                            .thenComparing(f -> f.toFile().lastModified())).orElse(null);
        }
    }
}
