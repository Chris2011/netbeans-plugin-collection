package io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.cli;

import io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.debug.DotnetDebugger;
import io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.nuget.PackageManagerWindow;
import io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.solution.SolutionParser;
import java.awt.event.ActionEvent;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Supplier;
import java.util.regex.Pattern;
import javax.swing.AbstractAction;
import javax.swing.Action;
import javax.swing.JComboBox;
import org.netbeans.spi.project.ActionProvider;
import org.openide.DialogDisplayer;
import org.openide.LifecycleManager;
import org.openide.NotifyDescriptor;
import org.openide.filesystems.FileObject;
import org.openide.filesystems.FileUtil;
import org.openide.util.Lookup;
import org.openide.util.NbBundle.Messages;

/** Build, Run, Test and so on through the .NET CLI: for the menu Run, the toolbar and the context menus. */
@Messages({
    "# {0} - project or solution",
    "# {1} - command",
    "TITLE_Output={0} ({1})",
    "TITLE_ChooseProject=Run Project",
    "MSG_NothingToRun=No project of this solution can be run."
})
public final class DotnetActions implements ActionProvider {

    private static final List<String> PROJECTS = List.of("csproj", "vbproj", "fsproj"); // the CLI cannot build C++
    private static final Pattern RUNNABLE = Pattern.compile(
            "<OutputType>\\s*(Win)?Exe\\s*<|\\bSdk\\s*=\\s*\"Microsoft\\.NET\\.Sdk\\.(Web|Worker|BlazorWebAssembly)\\b",
            Pattern.CASE_INSENSITIVE);

    private final FileObject folder;

    /** @param folder with the project or solution file */
    public DotnetActions(FileObject folder) {
        this.folder = folder;
    }

    @Override
    public String[] getSupportedActions() {
        return Arrays.stream(DotnetCommand.values()).map(c -> c.action).toArray(String[]::new);
    }

    @Override
    public boolean isActionEnabled(String action, Lookup context) {
        return target() != null;
    }

    @Override
    public void invokeAction(String action, Lookup context) {
        Arrays.stream(DotnetCommand.values()).filter(c -> c.action.equals(action)).forEach(c -> run(c, target()));
    }

    private FileObject target() {
        return Arrays.stream(folder.getChildren()).filter(f -> f.isData() && (f.hasExt("sln") || isProject(f)))
                .min((a, b) -> Boolean.compare(isProject(a), isProject(b))).orElse(null); // the solution first
    }

    private static boolean isProject(FileObject file) {
        return PROJECTS.contains(file.getExt().toLowerCase());
    }

    /** Context menu entries for a project or solution file; without a file they are disabled. */
    public static List<Action> menu(Supplier<FileObject> file) {
        List<Action> result = new ArrayList<>();
        for (DotnetCommand command : DotnetCommand.values()) {
            result.add(new AbstractAction(command.title()) {
                @Override
                public void actionPerformed(ActionEvent e) {
                    run(command, file.get());
                }

                @Override
                public boolean isEnabled() {
                    FileObject target = file.get();
                    return target != null && (target.hasExt("sln") || isProject(target));
                }
            });
        }
        result.add(null);
        result.add(PackageManagerWindow.action(file, () -> projects(file.get())));
        return result;
    }

    /** The projects of a solution, or the project itself. */
    private static List<FileObject> projects(FileObject file) {
        return file == null ? List.of() : !file.hasExt("sln") ? isProject(file) ? List.of(file) : List.of()
                : SolutionParser.parseSolution(file.getParent()).getProjects().stream()
                        .map(SolutionParser.ProjectInfo::getProjectFile).filter(f -> f != null && isProject(f)).toList();
    }

    /** The entries for the project or solution in {@code folder}. */
    public static List<Action> menuOf(FileObject folder) {
        return menu(new DotnetActions(folder)::target);
    }

    private static void run(DotnetCommand command, FileObject file) {
        boolean starts = command == DotnetCommand.RUN || command == DotnetCommand.DEBUG;
        FileObject target = starts && file != null && file.hasExt("sln") ? chooseRunnable(file) : file;
        File path = target == null ? null : FileUtil.toFile(target);
        if (path != null) {
            LifecycleManager.getDefault().saveAll();
            String title = Bundle.TITLE_Output(target.getName(), command.title());
            List<String> arguments = command.arguments(path.getPath());
            if (command == DotnetCommand.DEBUG) {
                DotnetDebugger.start(path, title, arguments);
            } else {
                DotnetRun.start(title, path.getParentFile(), arguments);
            }
        }
    }

    /** The CLI runs projects, not solutions. */
    private static FileObject chooseRunnable(FileObject solution) {
        List<FileObject> runnable = projects(solution).stream().filter(DotnetActions::isRunnable).toList();
        if (runnable.isEmpty()) {
            DialogDisplayer.getDefault().notify(new NotifyDescriptor.Message(Bundle.MSG_NothingToRun()));
            return null;
        }
        if (runnable.size() == 1) {
            return runnable.get(0);
        }
        JComboBox<String> names = new JComboBox<>(runnable.stream().map(FileObject::getName).toArray(String[]::new));
        Object answer = DialogDisplayer.getDefault().notify(new NotifyDescriptor(names, Bundle.TITLE_ChooseProject(),
                NotifyDescriptor.OK_CANCEL_OPTION, NotifyDescriptor.QUESTION_MESSAGE, null, null));
        return answer == NotifyDescriptor.OK_OPTION ? runnable.get(names.getSelectedIndex()) : null;
    }

    private static boolean isRunnable(FileObject project) {
        try {
            return isRunnable(project.asText());
        } catch (IOException ex) {
            return false; // deleted meanwhile
        }
    }

    static boolean isRunnable(String projectXml) {
        return RUNNABLE.matcher(projectXml).find();
    }
}
