package io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.executables;

import io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.options.DotnetCliOptions;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** Runs the .NET CLI of the options. */
public final class DotnetSdk {

    private DotnetSdk() {
    }

    /** @throws IllegalStateException when no CLI is set and none is in the PATH */
    public static ProcessBuilder command(List<String> arguments) {
        String cli = DotnetCliOptions.getInstance().getDotnetCli();
        if (cli == null || cli.isBlank()) {
            throw new IllegalStateException("No .NET CLI configured");
        }
        List<String> command = new ArrayList<>(List.of(cli));
        command.addAll(arguments);
        ProcessBuilder builder = new ProcessBuilder(command);
        builder.environment().put("DOTNET_CLI_UI_LANGUAGE", "en"); // for the parsers, and the IDE is English too
        builder.environment().put("DOTNET_NOLOGO", "1");
        return builder;
    }

    /** What a command prints. Not for the event thread. */
    public static List<String> run(String... arguments) {
        return run(null, List.of(arguments));
    }

    /** @param folder where the command runs, null for the current one */
    public static List<String> run(File folder, List<String> arguments) {
        ProcessBuilder builder = command(arguments).directory(folder).redirectErrorStream(true);
        try {
            Process process = builder.start();
            process.getOutputStream().close();
            String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            if (process.waitFor() != 0) {
                throw new IllegalStateException(String.join(" ", builder.command()) + ": " + output);
            }
            return output.lines().toList();
        } catch (IOException ex) {
            throw new IllegalStateException(ex);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(ex);
        }
    }

    /** The major version of the newest installed SDK, 0 without one. */
    public static int newest() {
        return newest(run("--list-sdks"));
    }

    static int newest(List<String> lines) {
        return lines.stream().map(line -> line.split("\\.")[0]).filter(major -> major.matches("\\d+"))
                .mapToInt(Integer::parseInt).max().orElse(0);
    }
}
