package io.github.chris2011.netbeans.plugins.android.devices;

import io.github.chris2011.netbeans.plugins.android.sdk.Adb;
import io.github.chris2011.netbeans.plugins.android.sdk.SdkCommand;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import static io.github.chris2011.netbeans.plugins.android.sdk.Adb.quote;

/** Files of a device. With an app they are read as that app, the only way to its private files; it has to be debuggable. */
record DeviceFiles(Adb adb, String serial, String app) {

    /** Every user of the shell may write here, and apps may read it. */
    private static final String EXCHANGE = "/data/local/tmp/";

    static List<String> debuggableApps(Adb adb, String serial) throws IOException {
        String names = adb.shell(serial, "for p in $(pm list packages -3 | cut -d: -f2); do run-as $p true 2>/dev/null </dev/null && echo $p; done; true");
        return names.lines().map(String::strip).filter(name -> !name.isEmpty()).sorted().toList();
    }

    List<RemoteEntry> list(String folder) throws IOException {
        String output = shell("ls -lA " + quote(folder + "/") + " 2>&1; true");
        List<RemoteEntry> entries = RemoteEntry.parse(output);
        if (entries.isEmpty() && output.contains("Permission denied")) {
            throw new IOException(output.strip());
        }
        return entries;
    }

    void createFolder(String path) throws IOException {
        shell(asApp() + "mkdir " + quote(path));
    }

    void delete(String path) throws IOException {
        shell(asApp() + "rm -r " + quote(path));
    }

    void upload(File file, String folder) throws IOException {
        if (app == null) {
            adb.copy("-s", serial, "push", file.getPath(), folder + "/");
            return;
        }
        String exchange = EXCHANGE + file.getName();
        try {
            adb.copy("-s", serial, "push", file.getPath(), EXCHANGE);
            shell(asApp() + "cp -r " + quote(exchange) + " " + quote(folder + "/"));
        } finally {
            shell("rm -rf " + quote(exchange));
        }
    }

    void download(String path, boolean folder, File target) throws IOException {
        if (app == null) {
            // into a folder that exists adb would put another one of the same name
            adb.copy("-s", serial, "pull", path, folder ? target.getParent() : target.getPath());
        } else if (folder) {
            if (!target.isDirectory() && !target.mkdirs()) {
                throw new IOException(target.getPath());
            }
            for (RemoteEntry entry : list(path)) {
                if (entry.type() != 'l') { // could lead back to a folder above
                    download(path + "/" + entry.name(), entry.isFolder(), new File(target, localName(entry.name())));
                }
            }
        } else {
            List<String> command = new ArrayList<>(adb.command("-s", serial, "exec-out"));
            command.add(asApp() + "cat " + quote(path));
            SdkCommand.runInto(target, command);
        }
    }

    /** Android allows names that would lead to another folder on Windows, or are not possible there. */
    static String localName(String name) {
        return name.replaceAll("[\\\\/:*?\"<>|]", "_");
    }

    private String shell(String command) throws IOException {
        return adb.shell(serial, command.startsWith("ls ") ? asApp() + command : command);
    }

    private String asApp() {
        return app == null ? "" : "run-as " + app + " ";
    }
}
