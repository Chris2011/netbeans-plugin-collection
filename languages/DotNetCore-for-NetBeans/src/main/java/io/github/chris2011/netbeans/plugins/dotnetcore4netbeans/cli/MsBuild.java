package io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.cli;

import io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.options.DotnetCliOptions;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.openide.util.BaseUtilities;

/** The MSBuild of Visual Studio, for old projects the .NET CLI cannot build. */
public final class MsBuild {

    private static final Logger LOG = Logger.getLogger(MsBuild.class.getName());
    private static final Pattern SDK = Pattern.compile("<(?:Project|Import)\\b[^>]*\\bSdk\\s*=|<Sdk\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern PROJECT = Pattern.compile("(?m)^Project\\(\"[^\"]*\"\\)\\s*=\\s*\"[^\"]*\",\\s*\"([^\"]+proj)\"");
    private static final Pattern NAME = Pattern.compile("<AssemblyName>\\s*([^<$]+?)\\s*</AssemblyName>");
    /** Comes with .NET Framework. It only knows C# 5 and does not load packages. */
    private static final String FRAMEWORK = "Microsoft.NET\\Framework64\\v4.0.30319\\MSBuild.exe";

    private MsBuild() {
    }

    /** Whether a project is of the kind before the SDK, or a solution has one. */
    static boolean isNeeded(File file) {
        try {
            String text = read(file);
            if (!file.getName().endsWith(".sln")) {
                return !SDK.matcher(text).find();
            }
            for (Matcher project = PROJECT.matcher(text); project.find();) {
                File found = new File(file.getParentFile(), project.group(1).replace('\\', '/'));
                if (found.isFile() && !SDK.matcher(read(found)).find()) {
                    return true;
                }
            }
        } catch (IOException ex) {
            LOG.log(Level.FINE, "the CLI will say what is wrong", ex);
        }
        return false;
    }

    private static String read(File file) throws IOException {
        return Files.readString(file.toPath(), StandardCharsets.ISO_8859_1); // old files are not always UTF-8
    }

    /** The one of the options, of the newest Visual Studio, of .NET Framework or Mono; null without one. Not for the event thread. */
    public static File find() {
        String chosen = DotnetCliOptions.getInstance().getPath(DotnetCliOptions.MSBUILD_PATH);
        if (!chosen.isEmpty()) {
            return new File(chosen);
        }
        if (!BaseUtilities.isWindows()) {
            String path = System.getenv("PATH");
            return Arrays.stream((path == null ? "" : path).split(File.pathSeparator)).map(p -> new File(p, "msbuild"))
                    .filter(File::isFile).findFirst().orElse(null);
        }
        File installed = visualStudio();
        File framework = new File(System.getenv("SystemRoot"), FRAMEWORK);
        return installed != null ? installed : framework.isFile() ? framework : null;
    }

    private static File visualStudio() {
        File vswhere = new File(String.valueOf(System.getenv("ProgramFiles(x86)")), "Microsoft Visual Studio/Installer/vswhere.exe");
        if (!vswhere.isFile()) {
            return null;
        }
        try {
            Process process = new ProcessBuilder(vswhere.getPath(), "-latest", "-products", "*", "-utf8",
                    "-requires", "Microsoft.Component.MSBuild", "-find", "MSBuild\\**\\Bin\\MSBuild.exe").start();
            process.getOutputStream().close();
            return new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8).lines().map(File::new)
                    .filter(File::isFile).findFirst().orElse(null);
        } catch (IOException ex) {
            LOG.log(Level.INFO, "vswhere did not run", ex);
            return null;
        }
    }

    static ProcessBuilder command(File msbuild, DotnetCommand command, File target) {
        List<String> line = new ArrayList<>(List.of(msbuild.getPath(), target.getPath(), "/nologo", "/m", "/v:minimal",
                "/p:GenerateFullPaths=true")); // for the links in the Output window
        String goal = switch (command) {
            case REBUILD -> "Rebuild";
            case CLEAN -> "Clean";
            case RESTORE -> "Restore";
            case PUBLISH -> "Publish";
            default -> "Build";
        };
        line.add("/t:" + goal);
        if (command == DotnetCommand.DEBUG) {
            line.add("/p:Configuration=Debug");
        }
        if (!msbuild.getPath().endsWith(FRAMEWORK)) {
            line.add("/p:RestorePackagesConfig=true");
            if (command != DotnetCommand.CLEAN && command != DotnetCommand.RESTORE) {
                line.add("/restore");
            }
        }
        if (!target.getName().endsWith(".sln")) {
            line.add("/p:SolutionDir=" + solutionFolder(target.getParentFile()).getPath() + "/"); // the packages are there
        }
        ProcessBuilder builder = new ProcessBuilder(line);
        builder.environment().put("VSLANG", "1033"); // English, as the IDE
        return builder;
    }

    private static File solutionFolder(File folder) {
        for (File f = folder; f != null; f = f.getParentFile()) {
            String[] solutions = f.list((dir, name) -> name.endsWith(".sln"));
            if (solutions != null && solutions.length > 0) {
                return f;
            }
        }
        return folder;
    }

    /** The program of the last build, null without one. */
    static Path program(File project) throws IOException {
        Matcher name = NAME.matcher(read(project));
        String file = (name.find() ? name.group(1) : project.getName().replaceFirst("\\.[^.]+$", "")) + ".exe";
        Path bin = project.getParentFile().toPath().resolve("bin");
        if (!Files.isDirectory(bin)) {
            return null;
        }
        try (Stream<Path> files = Files.walk(bin)) {
            return files.filter(f -> f.getFileName().toString().equalsIgnoreCase(file))
                    .max(Comparator.comparing(f -> f.toFile().lastModified())).orElse(null);
        }
    }
}
