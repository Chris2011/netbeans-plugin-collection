package io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.projecttypes.universal;

import io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.executables.DotnetSdk;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutionException;
import org.netbeans.api.extexecution.ExecutionDescriptor;
import org.netbeans.api.extexecution.ExecutionService;
import org.netbeans.api.progress.ProgressHandle;
import org.netbeans.api.project.FileOwnerQuery;
import org.netbeans.api.project.Project;
import org.netbeans.api.project.ui.OpenProjects;
import org.openide.WizardDescriptor;
import org.openide.awt.NotificationDisplayer;
import org.openide.filesystems.FileObject;
import org.openide.filesystems.FileUtil;
import org.openide.util.NbBundle.Messages;

/** Creates what the user chose in the wizard with the .NET CLI and opens it. Not for the event thread. */
@Messages({
    "# {0} - project or solution",
    "MSG_Creating=Creating {0}",
    "# {0} - project or solution",
    "MSG_Created={0} was created.",
    "MSG_CreateFailed=The .NET CLI could not create the project",
    "MSG_CreateFailedDetail=See the Output window for its message."
})
final class ProjectCreation implements Runnable {

    private final String mode;
    private final String solutionName;
    private final String projectName;
    private final File folder;
    private final File existingSolution;
    private final boolean sameFolder;
    private final String template;
    private final String language;
    private final List<String> options;

    ProjectCreation(WizardDescriptor wizard) {
        mode = (String) wizard.getProperty("solutionMode");
        projectName = (String) wizard.getProperty("projectName");
        solutionName = (String) wizard.getProperty("solutionName");
        String existing = (String) wizard.getProperty("existingSolution");
        existingSolution = "addToExisting".equals(mode) ? new File(existing) : null;
        folder = existingSolution != null ? existingSolution.getParentFile() : (File) wizard.getProperty("solutionDir");
        sameFolder = Boolean.TRUE.equals(wizard.getProperty("sameDir"));
        DotNetTemplate chosen = (DotNetTemplate) wizard.getProperty("projectTemplate");
        template = chosen == null ? null : chosen.getShortName();
        String wanted = (String) wizard.getProperty("language");
        language = wanted == null ? "C#" : wanted;
        options = options(wizard);
    }

    /** Only what the user changed: the rest is the default of the template. */
    private static List<String> options(WizardDescriptor wizard) {
        List<String> result = new ArrayList<>();
        if (wizard.getProperty("templateParameters") instanceof List<?> parameters) {
            for (Object o : parameters) {
                DotNetTemplateParameter parameter = (DotNetTemplateParameter) o;
                Object value = wizard.getProperty("param_" + parameter.getName());
                String text = value == null ? "" : value.toString().strip();
                String usual = parameter.getDefaultValue();
                if (usual == null) {
                    usual = parameter.isBoolean() ? "false" : "";
                }
                if (DotNetTemplateService.NET_FRAMEWORKS.contains(text)) {
                    result.addAll(List.of("--target-framework-override", text));
                    Object version = wizard.getProperty("param_langVersion");
                    boolean unset = version == null || version.toString().isBlank();
                    if (unset && !"F#".equals(wizard.getProperty("language"))) {
                        result.addAll(List.of("--langVersion", "latest")); // the templates need more than C# 7.3
                    }
                } else if (!text.isEmpty() && !text.equalsIgnoreCase(usual)) {
                    result.addAll(List.of("--" + parameter.getName(), text));
                }
            }
        }
        return result;
    }

    private File target() {
        return "projectWithSolution".equals(mode) && sameFolder ? folder : new File(folder, projectName);
    }

    /** The calls of the .NET CLI, without the command itself. They run one after the other in {@link #folder}. */
    List<List<String>> commands(int sdk) {
        List<List<String>> result = new ArrayList<>();
        boolean solution = "projectWithSolution".equals(mode) || "solutionOnly".equals(mode);
        if (solution) {
            List<String> create = new ArrayList<>(List.of("new", "sln", "-n", solutionName));
            if (sdk >= 10) { // it would write the new format .slnx, which the plugin does not read
                create.addAll(List.of("--format", "sln"));
            }
            result.add(create);
        }
        if (!"solutionOnly".equals(mode)) {
            File target = target();
            List<String> create = new ArrayList<>(List.of("new", template, "-lang", language, "-n", projectName,
                    "-o", target.getPath()));
            create.addAll(options);
            result.add(create);
            if (!"projectOnly".equals(mode)) {
                String extension = switch (language) {
                    case "F#" -> ".fsproj";
                    case "VB" -> ".vbproj";
                    default -> ".csproj";
                };
                String file = existingSolution != null ? existingSolution.getName() : solutionName + ".sln";
                result.add(List.of("sln", file, "add", new File(target, projectName + extension).getPath()));
            }
        }
        return result;
    }

    @Override
    public void run() {
        String name = "solutionOnly".equals(mode) ? solutionName : projectName;
        ProgressHandle progress = ProgressHandle.createHandle(Bundle.MSG_Creating(name));
        progress.start();
        try {
            folder.mkdirs();
            for (List<String> arguments : commands(DotnetSdk.newest())) {
                ExecutionDescriptor descriptor = new ExecutionDescriptor().controllable(true).frontWindow(true);
                Integer exit = ExecutionService.newService(() -> DotnetSdk.command(arguments).directory(folder)
                        .redirectErrorStream(true).start(), descriptor, Bundle.MSG_Creating(name)).run().get();
                if (exit != 0) {
                    notify(NotificationDisplayer.Priority.HIGH, Bundle.MSG_CreateFailed(), Bundle.MSG_CreateFailedDetail());
                    return;
                }
            }
            if ("winforms".equals(template) && options.contains("--target-framework-override")) {
                Path program = target().toPath().resolve("Program.cs");
                if (Files.exists(program)) {
                    Files.writeString(program, forNetFramework(Files.readString(program)));
                }
            }
            open("projectOnly".equals(mode) ? new File(folder, projectName) : folder);
            notify(NotificationDisplayer.Priority.NORMAL, Bundle.MSG_Created(name), folder.getPath());
        } catch (ExecutionException ex) {
            notify(NotificationDisplayer.Priority.HIGH, Bundle.MSG_CreateFailed(), String.valueOf(ex.getCause().getMessage()));
        } catch (IOException ex) {
            notify(NotificationDisplayer.Priority.HIGH, Bundle.MSG_CreateFailed(), String.valueOf(ex.getMessage()));
        } catch (CancellationException ex) {
            // stopped by the user
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        } finally {
            progress.finish();
        }
    }

    /** The template starts with a class that only .NET 6 and newer generate. */
    static String forNetFramework(String program) {
        return program.replaceAll("(?m)^([ \\t]*)ApplicationConfiguration\\.Initialize\\(\\);",
                "$1Application.EnableVisualStyles();\n$1Application.SetCompatibleTextRenderingDefault(false);");
    }

    private static void open(File created) {
        FileUtil.refreshFor(created);
        FileObject target = FileUtil.toFileObject(FileUtil.normalizeFile(created));
        Project project = target == null ? null : FileOwnerQuery.getOwner(target);
        if (project != null) {
            OpenProjects.getDefault().open(new Project[] {project}, true, true);
        }
    }

    private static void notify(NotificationDisplayer.Priority priority, String title, String detail) {
        NotificationDisplayer.getDefault().notify(title, priority.getIcon(), detail, null, priority);
    }
}
