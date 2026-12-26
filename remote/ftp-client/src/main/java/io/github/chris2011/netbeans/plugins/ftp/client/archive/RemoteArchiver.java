package io.github.chris2011.netbeans.plugins.ftp.client.archive;

import io.github.chris2011.netbeans.plugins.ftp.client.connection.Protocol;
import io.github.chris2011.netbeans.plugins.ftp.client.remote.CommandResult;
import io.github.chris2011.netbeans.plugins.ftp.client.remote.RemoteException;

import io.github.chris2011.netbeans.plugins.ftp.client.remote.FtpClient;
import io.github.chris2011.netbeans.plugins.ftp.client.remote.FtpFile;
import io.github.chris2011.netbeans.plugins.ftp.client.shared.RemoteErrors;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import org.netbeans.api.progress.ProgressHandle;
import org.openide.DialogDescriptor;
import org.openide.DialogDisplayer;
import org.openide.NotifyDescriptor;
import org.openide.awt.StatusDisplayer;
import org.openide.util.RequestProcessor;

/**
 * Packs and unpacks archives directly on the server:
 * <ul>
 * <li>SFTP: runs tar/zip/unzip/... through the SSH shell</li>
 * <li>other protocols with configured PHP helper: via {@link PhpArchiveHelper}</li>
 * <li>otherwise the user gets a message how to enable it</li>
 * </ul>
 */
public final class RemoteArchiver {

    private static final RequestProcessor RP = new RequestProcessor("RemoteArchiver", 2);
    private static final int EXIT_TOOL_MISSING = 127;

    /** Archive formats that can be created. */
    public enum Format {
        ZIP("ZIP (.zip)", ".zip", "zip"),
        TAR_GZ("Tar Gzip (.tar.gz)", ".tar.gz", "tar"),
        TAR_BZ2("Tar Bzip2 (.tar.bz2)", ".tar.bz2", "tar"),
        TAR_XZ("Tar XZ (.tar.xz)", ".tar.xz", "tar"),
        TAR("Tar (.tar)", ".tar", "tar");

        final String label;
        final String extension;
        final String tool;

        Format(String label, String extension, String tool) {
            this.label = label;
            this.extension = extension;
            this.tool = tool;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private enum Method {
        SSH, PHP, NONE
    }

    private RemoteArchiver() {
    }

    private static Method method(FtpClient client) {
        if (client.supportsCommandExecution()) {
            return Method.SSH;
        }
        if (client.getConnection().hasWebHelper()) {
            return Method.PHP;
        }
        return Method.NONE;
    }

    /**
     * @return true if the file name has an extension that can be extracted
     */
    public static boolean isArchive(String fileName) {
        return extractCommand(fileName) != null;
    }

    /**
     * Asks for archive name and format and packs the given files on the server.
     *
     * @param client    connected client
     * @param directory remote directory containing the files (archive is created there)
     * @param files     files/folders to pack (all children of {@code directory})
     * @param onSuccess called (in a background thread) with the directory after success
     */
    public static void compress(FtpClient client, String directory, List<FtpFile> files, Consumer<String> onSuccess) {
        if (files.isEmpty()) {
            return;
        }
        if (!checkSupported(client)) {
            return;
        }

        Method method = method(client);
        List<Format> formats = new ArrayList<>();
        for (Format f : Format.values()) {
            if (method == Method.SSH || PhpArchiveHelper.supports(f)) {
                formats.add(f);
            }
        }
        ArchiveOptionsPanel panel = new ArchiveOptionsPanel();
        panel.setup(files.size() == 1
                ? "Pack \u201c" + files.get(0).getName() + "\u201d"
                : "Pack " + files.size() + " items",
            files.size() == 1 ? files.get(0).getName() : "archive",
            formats,
            method == Method.SSH ? "Runs via SSH" : "Runs via the PHP helper ("
                + client.getConnection().getWebUrl() + ")");

        DialogDescriptor dd = new DialogDescriptor(panel, "Pack on the server");
        if (DialogDisplayer.getDefault().notify(dd) != DialogDescriptor.OK_OPTION) {
            return;
        }
        Format format = panel.getFormat();
        String baseName = panel.getArchiveName();
        if (format == null || baseName.isEmpty() || baseName.contains("/") || baseName.contains("\\")) {
            RemoteErrors.showMessage("Pack", "Invalid archive name: " + baseName, NotifyDescriptor.WARNING_MESSAGE);
            return;
        }
        String archiveName = baseName.toLowerCase(Locale.ROOT).endsWith(format.extension)
            ? baseName : baseName + format.extension;

        if (method == Method.PHP) {
            List<String> itemNames = new ArrayList<>();
            for (FtpFile f : files) {
                itemNames.add(f.getName());
            }
            runPhp(directory, "Packing " + archiveName, "Packing " + archiveName + " failed", onSuccess,
                () -> PhpArchiveHelper.compress(client, directory, itemNames, archiveName, format));
            return;
        }

        StringBuilder names = new StringBuilder();
        StringBuilder dotNames = new StringBuilder();
        for (FtpFile f : files) {
            names.append(' ').append(quote(f.getName()));
            // "./" prefix protects names starting with "-" (zip has no "--")
            dotNames.append(' ').append(quote("./" + f.getName()));
        }
        String archive = quote("./" + archiveName);
        String packCommand = switch (format) {
            case ZIP -> "zip -r -q -y " + archive + dotNames;
            case TAR_GZ -> "tar -czf " + archive + " --" + names;
            case TAR_BZ2 -> "tar -cjf " + archive + " --" + names;
            case TAR_XZ -> "tar -cJf " + archive + " --" + names;
            case TAR -> "tar -cf " + archive + " --" + names;
        };
        run(client, directory, format.tool, packCommand,
            "Packing " + archiveName, "Packing " + archiveName + " failed",
            archiveName + " was created", onSuccess);
    }

    /**
     * Extracts the given archive into its own directory on the server.
     */
    public static void extract(FtpClient client, FtpFile archiveFile, Consumer<String> onSuccess) {
        String[] cmd = extractCommand(archiveFile.getName());
        if (cmd == null) {
            RemoteErrors.showMessage("Unpack",
                "“" + archiveFile.getName() + "” is not a supported archive.\n\n"
                    + "Supported: .zip, .tar, .tar.gz/.tgz, .tar.bz2/.tbz2, .tar.xz/.txz, .gz, .bz2, .xz, .7z, .rar",
                NotifyDescriptor.WARNING_MESSAGE);
            return;
        }
        if (!checkSupported(client)) {
            return;
        }
        String directory = archiveFile.getParentPath() == null ? "/" : archiveFile.getParentPath();
        if (method(client) == Method.PHP) {
            if (!PhpArchiveHelper.canExtract(archiveFile.getName())) {
                RemoteErrors.showMessage("Unpack",
                    "The PHP helper cannot unpack “" + archiveFile.getName() + "”.\n\n"
                        + "Supported: .zip, .tar, .tar.gz/.tgz, .tar.bz2/.tbz2, .gz",
                    NotifyDescriptor.WARNING_MESSAGE);
                return;
            }
            runPhp(directory, "Unpacking " + archiveFile.getName(),
                "Unpacking " + archiveFile.getName() + " failed", onSuccess,
                () -> PhpArchiveHelper.extract(client, directory, archiveFile.getName()));
            return;
        }
        run(client, directory, cmd[0], cmd[1],
            "Unpacking " + archiveFile.getName(), "Unpacking " + archiveFile.getName() + " failed",
            archiveFile.getName() + " was unpacked", onSuccess);
    }

    /**
     * @return {tool, command} or null if the file type is not supported
     */
    private static String[] extractCommand(String fileName) {
        String lower = fileName.toLowerCase(Locale.ROOT);
        String f = quote("./" + fileName);
        if (lower.endsWith(".tar.gz") || lower.endsWith(".tgz")) {
            return new String[]{"tar", "tar -xzf " + f};
        }
        if (lower.endsWith(".tar.bz2") || lower.endsWith(".tbz2") || lower.endsWith(".tbz")) {
            return new String[]{"tar", "tar -xjf " + f};
        }
        if (lower.endsWith(".tar.xz") || lower.endsWith(".txz")) {
            return new String[]{"tar", "tar -xJf " + f};
        }
        if (lower.endsWith(".tar")) {
            return new String[]{"tar", "tar -xf " + f};
        }
        if (lower.endsWith(".zip")) {
            return new String[]{"unzip", "unzip -o -q " + f};
        }
        if (lower.endsWith(".7z")) {
            return new String[]{"7z", "7z x -y " + f};
        }
        if (lower.endsWith(".rar")) {
            return new String[]{"unrar", "unrar x -o+ " + f};
        }
        if (lower.endsWith(".gz")) {
            return new String[]{"gzip", "gzip -dc " + f + " > " + quote("./" + stripExt(fileName, 3))};
        }
        if (lower.endsWith(".bz2")) {
            return new String[]{"bzip2", "bzip2 -dc " + f + " > " + quote("./" + stripExt(fileName, 4))};
        }
        if (lower.endsWith(".xz")) {
            return new String[]{"xz", "xz -dc " + f + " > " + quote("./" + stripExt(fileName, 3))};
        }
        return null;
    }

    private static String stripExt(String name, int len) {
        String base = name.substring(0, name.length() - len);
        return base.isEmpty() ? name + ".out" : base;
    }

    private static boolean checkSupported(FtpClient client) {
        if (!client.isConnected()) {
            RemoteErrors.showMessage("Pack/Unpack", "Not connected.", NotifyDescriptor.WARNING_MESSAGE);
            return false;
        }
        if (method(client) == Method.NONE) {
            Protocol protocol = client.getConnection().getProtocol();
            RemoteErrors.showMessage("Pack/Unpack is not set up",
                "The server cannot run commands via " + protocol.name() + ".\n\n"
                    + "Options:\n"
                    + "• Set up the PHP helper: Edit connection → Advanced options → "
                    + "enter the web address (e.g. https://example.com) and the matching server folder "
                    + "(e.g. /example.com). Requires PHP on the web space.\n"
                    + "• Or use an SFTP connection if SSH access is available.",
                NotifyDescriptor.INFORMATION_MESSAGE);
            return false;
        }
        return true;
    }

    private static void run(FtpClient client, String directory, String tool, String command,
            String progressText, String failureText, String successText, Consumer<String> onSuccess) {
        // Check the tool first so a missing program yields a clear message instead of "command not found"
        String script = "command -v " + tool + " >/dev/null 2>&1 || { echo \"The program '" + tool
            + "' is not installed on the server.\" >&2; exit " + EXIT_TOOL_MISSING + "; }; "
            + "cd " + quote(directory) + " && " + command;

        RP.post(() -> {
            ProgressHandle handle = ProgressHandle.createHandle(progressText);
            handle.start();
            handle.switchToIndeterminate();
            try {
                CommandResult result = client.executeCommand(script);
                if (result.exitCode() == EXIT_TOOL_MISSING) {
                    RemoteErrors.showMessage("Not available on the server",
                        failureText + ".\n\n" + nonEmpty(result.output(),
                            "The program '" + tool + "' is not available on the server."),
                        NotifyDescriptor.WARNING_MESSAGE);
                } else if (!result.isSuccess()) {
                    RemoteErrors.show("Server error", failureText,
                        new RemoteException("Command exited with code " + result.exitCode(), result.output()));
                } else {
                    StatusDisplayer.getDefault().setStatusText(successText);
                    if (onSuccess != null) {
                        onSuccess.accept(directory);
                    }
                }
            } catch (IOException e) {
                RemoteErrors.show("Server error", failureText, e);
            } finally {
                handle.finish();
            }
        });
    }

    private interface PhpCall {
        String call() throws IOException;
    }

    private static void runPhp(String directory, String progressText, String failureText,
            Consumer<String> onSuccess, PhpCall call) {
        RP.post(() -> {
            ProgressHandle handle = ProgressHandle.createHandle(progressText);
            handle.start();
            handle.switchToIndeterminate();
            try {
                String message = call.call();
                StatusDisplayer.getDefault().setStatusText(message);
                if (onSuccess != null) {
                    onSuccess.accept(directory);
                }
            } catch (IOException e) {
                RemoteErrors.show("Server error", failureText, e);
            } finally {
                handle.finish();
            }
        });
    }

    private static String nonEmpty(String s, String fallback) {
        return s == null || s.isBlank() ? fallback : s;
    }

    /**
     * Quotes a value for a POSIX shell.
     */
    static String quote(String value) {
        return "'" + value.replace("'", "'\\''") + "'";
    }
}
