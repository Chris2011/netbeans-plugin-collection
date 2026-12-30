package io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.filetypes.cs.lsp;

import io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.executables.DotnetSdk;
import java.io.File;
import java.util.Arrays;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Stream;
import org.netbeans.api.progress.ProgressHandle;
import org.netbeans.modules.lsp.client.spi.ServerRestarter;
import org.openide.awt.NotificationDisplayer;
import org.openide.modules.Places;
import org.openide.util.NbBundle.Messages;
import org.openide.util.RequestProcessor;
import org.openide.util.Utilities;

/** Finds csharp-ls, the language server for C#, and installs it when the user wants it. */
@Messages({
    "MSG_ServerMissing=C# language server is not installed",
    "MSG_InstallServer=Install csharp-ls for code completion, Go to Declaration and Find Usages",
    "MSG_Installing=Installing the C# language server",
    "MSG_Installed=C# language server installed",
    "MSG_InstallFailed=The C# language server could not be installed"
})
final class CSharpServerInstallation {

    private static final Logger LOG = Logger.getLogger(CSharpServerInstallation.class.getName());
    private static final RequestProcessor RP = new RequestProcessor(CSharpServerInstallation.class);
    private static final String COMMAND = Utilities.isWindows() ? "csharp-ls.exe" : "csharp-ls";
    /** The projects that wait for the server. */
    private static final Set<ServerRestarter> WAITING = ConcurrentHashMap.newKeySet();
    private static final AtomicBoolean ASKED = new AtomicBoolean();

    private CSharpServerInstallation() {
    }

    /** The server, first the one of the IDE, then one the user installed; null without one. */
    static File find() {
        String path = System.getenv("PATH");
        Stream<File> folders = Stream.concat(Stream.of(folder(), new File(System.getProperty("user.home"), ".dotnet/tools")),
                Arrays.stream((path == null ? "" : path).split(File.pathSeparator)).filter(p -> !p.isBlank()).map(File::new));
        return folders.map(folder -> new File(folder, COMMAND)).filter(File::isFile).findFirst().orElse(null);
    }

    private static File folder() {
        return new File(Places.getUserDirectory(), "csharp-ls");
    }

    /** The newest version that runs on the SDK, null for the newest of all: each one needs the .NET of its time. */
    static String version(int sdk) {
        return switch (sdk) {
            case 8 -> "0.16.0";
            case 9 -> "0.20.0";
            case 10 -> "0.28.0";
            default -> null;
        };
    }

    /** Asks once per start of the IDE; a server that is there afterwards starts in every project that wants it. */
    static void offer(ServerRestarter restarter) {
        if (restarter != null) {
            WAITING.add(restarter);
        }
        if (ASKED.compareAndSet(false, true)) {
            NotificationDisplayer.getDefault().notify(Bundle.MSG_ServerMissing(),
                    NotificationDisplayer.Priority.NORMAL.getIcon(), Bundle.MSG_InstallServer(), e -> RP.post(CSharpServerInstallation::install));
        }
    }

    private static void install() {
        ProgressHandle progress = ProgressHandle.createHandle(Bundle.MSG_Installing());
        progress.start();
        try {
            String version = version(DotnetSdk.newest());
            Stream<String> arguments = Stream.of("tool", "install", "csharp-ls", "--tool-path", folder().getPath());
            DotnetSdk.run((version == null ? arguments : Stream.concat(arguments, Stream.of("--version", version)))
                    .toArray(String[]::new));
            WAITING.forEach(ServerRestarter::restart);
            WAITING.clear();
            NotificationDisplayer.getDefault().notify(Bundle.MSG_Installed(),
                    NotificationDisplayer.Priority.NORMAL.getIcon(), folder().getPath(), null);
        } catch (IllegalStateException ex) { // no network, no SDK, a too old SDK
            LOG.log(Level.INFO, "csharp-ls was not installed", ex);
            ASKED.set(false);
            NotificationDisplayer.getDefault().notify(Bundle.MSG_InstallFailed(),
                    NotificationDisplayer.Priority.HIGH.getIcon(), ex.getMessage(), null);
        } finally {
            progress.finish();
        }
    }
}
