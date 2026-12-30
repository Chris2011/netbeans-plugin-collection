package io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.debug;

import io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.options.DotnetCliOptions;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Stream;
import org.netbeans.api.progress.ProgressHandle;
import org.openide.awt.NotificationDisplayer;
import org.openide.modules.Places;
import org.openide.util.BaseUtilities;
import org.openide.util.NbBundle.Messages;
import org.openide.util.RequestProcessor;

/** Finds netcoredbg, the free debugger for .NET, and installs it when the user wants it. */
@Messages({
    "MSG_DebuggerMissing=The debugger for .NET is not installed",
    "# {0} - address",
    "MSG_InstallDebugger=Install netcoredbg (4 MB) from {0}",
    "MSG_NoDebugger=There is no netcoredbg for this computer. Put your own build on the PATH.",
    "MSG_InstallingDebugger=Installing the debugger for .NET",
    "MSG_DebuggerInstalled=Debugger for .NET installed",
    "MSG_DebuggerFailed=The debugger for .NET could not be installed"
})
public final class NetCoreDbg {

    private static final Logger LOG = Logger.getLogger(NetCoreDbg.class.getName());
    private static final RequestProcessor RP = new RequestProcessor(NetCoreDbg.class);
    private static final String COMMAND = BaseUtilities.isWindows() ? "netcoredbg.exe" : "netcoredbg";
    private static final String RELEASES = "https://github.com/Samsung/netcoredbg/releases/download/";

    /** One file of a release. The checksum is fixed here: only this very file runs. */
    record Download(String file, String sha256) {

        URI address() {
            return URI.create(RELEASES + file);
        }
    }

    private NetCoreDbg() {
    }

    /** The debugger of the options, the one of the IDE, then one from the PATH; null without one. */
    public static File find() {
        String chosen = DotnetCliOptions.getInstance().getPath(DotnetCliOptions.DEBUGGER_PATH);
        if (!chosen.isEmpty()) {
            return new File(chosen);
        }
        String path = System.getenv("PATH");
        return Stream.concat(Stream.of(new File(folder(), "netcoredbg")),
                Arrays.stream((path == null ? "" : path).split(File.pathSeparator)).filter(p -> !p.isBlank()).map(File::new))
                .map(folder -> new File(folder, COMMAND)).filter(File::isFile).findFirst().orElse(null);
    }

    private static File folder() {
        return new File(Places.getUserDirectory(), "netcoredbg");
    }

    /** @return null when there is none for the system */
    static Download download(String os, String arch) {
        boolean arm = arch.equals("aarch64");
        if (os.startsWith("Windows")) {
            return new Download("3.2.0-1092/netcoredbg-win64.zip", "3c410a45fa502415203a94fcb88654af65bf8e3dac158a5527a722e7a6b9274a");
        } else if (os.startsWith("Mac")) { // the newest release has no file for Intel
            return arm ? new Download("3.2.0-1092/netcoredbg-osx-arm64.zip", "f4fa33b3ff874910cc184b4bb3b9c56d0abdf5c6521cee0b144d7c6e4a6e59ea")
                    : new Download("3.1.3-1062/netcoredbg-osx-amd64.tar.gz", "49459b066836b6a452f418501d7ecab57bcd7e60d8464faac21ff70b496b8634");
        } else if (os.startsWith("Linux")) {
            return arm ? new Download("3.2.0-1092/netcoredbg-linux-arm64.tar.gz", "065ff49badec8a695dbea2de6ab6a330c774a191e426a217ab8cc05250627ccb")
                    : new Download("3.2.0-1092/netcoredbg-linux-amd64.tar.gz", "080eb3b2d2152465f599d3b33d1ee6e747794e11cc0a3773ec689f5e5f2c5afa");
        }
        return null;
    }

    /** @return where the debugger for this computer comes from, null when there is none */
    public static URI address() {
        Download download = download();
        return download == null ? null : download.address();
    }

    private static Download download() {
        return download(System.getProperty("os.name"), System.getProperty("os.arch"));
    }

    /** Installs without asking: the user pressed the button. {@code then} runs after the installation. */
    public static void install(Runnable then) {
        RP.post(() -> install(download(), then));
    }

    /** Asks first; {@code then} runs after the installation. */
    static void offer(Runnable then) {
        Download download = download();
        NotificationDisplayer.getDefault().notify(Bundle.MSG_DebuggerMissing(), NotificationDisplayer.Priority.HIGH.getIcon(),
                download == null ? Bundle.MSG_NoDebugger() : Bundle.MSG_InstallDebugger(download.address()),
                download == null ? null : e -> RP.post(() -> install(download, then)));
    }

    private static void install(Download download, Runnable then) {
        ProgressHandle progress = ProgressHandle.createHandle(Bundle.MSG_InstallingDebugger());
        progress.start();
        Path archive = null;
        try {
            Files.createDirectories(folder().toPath());
            archive = Files.createTempFile("netcoredbg", ".archive");
            HttpClient client = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL)
                    .connectTimeout(Duration.ofSeconds(30)).build();
            HttpResponse<Path> answer = client.send(HttpRequest.newBuilder(download.address()).timeout(Duration.ofMinutes(5)).build(),
                    HttpResponse.BodyHandlers.ofFile(archive));
            if (answer.statusCode() != 200) {
                throw new IOException("HTTP " + answer.statusCode() + ": " + download.address());
            }
            unpack(archive, download.sha256, folder());
            NotificationDisplayer.getDefault().notify(Bundle.MSG_DebuggerInstalled(),
                    NotificationDisplayer.Priority.NORMAL.getIcon(), folder().getPath(), null);
            then.run();
        } catch (IOException ex) {
            LOG.log(Level.INFO, "netcoredbg was not installed", ex);
            NotificationDisplayer.getDefault().notify(Bundle.MSG_DebuggerFailed(), NotificationDisplayer.Priority.HIGH.getIcon(),
                    String.valueOf(ex.getMessage()), null);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        } finally {
            progress.finish();
            if (archive != null) {
                archive.toFile().delete();
            }
        }
    }

    static void unpack(Path archive, String sha256, File folder) throws IOException, InterruptedException {
        String actual = sha256(archive);
        if (!actual.equals(sha256)) {
            throw new IOException("Wrong checksum: " + actual);
        }
        // the tar of Windows and macOS reads zip files too, another one on the PATH may not
        String tar = BaseUtilities.isWindows() ? System.getenv("SystemRoot") + "\\System32\\tar.exe" : "tar";
        Process process = new ProcessBuilder(tar, "-xf", archive.toString(), "-C", folder.getPath()).redirectErrorStream(true).start();
        String output;
        try (InputStream in = process.getInputStream()) {
            output = new String(in.readAllBytes());
        }
        if (process.waitFor() != 0) {
            throw new IOException(output);
        }
    }

    private static String sha256(Path file) throws IOException {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(file)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex); // every Java has it
        }
    }
}
