package io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.project.csharp.nodes.DependenciesNode;

import io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.cli.DotnetRun;
import io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.nuget.PackageManagerWindow;
import java.awt.event.ActionEvent;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import javax.swing.AbstractAction;
import javax.swing.Action;
import org.netbeans.api.annotations.common.StaticResource;
import org.openide.DialogDisplayer;
import org.openide.NotifyDescriptor;
import org.openide.filesystems.FileChooserBuilder;
import org.openide.filesystems.FileObject;
import org.openide.filesystems.FileUtil;
import org.openide.nodes.AbstractNode;
import org.openide.nodes.Children;
import org.openide.util.NbBundle.Messages;

/** Frameworks, NuGet packages and project references of a project. The .NET CLI adds and removes them. */
@Messages({
    "LBL_Dependencies=Dependencies",
    "ACT_AddPackage=Add NuGet Package...",
    "ACT_AddReference=Add Project Reference...",
    "LBL_Package=Package, or package@version:"
})
public class DependenciesNode extends AbstractNode {

    @StaticResource
    private static final String IMAGE = "io/github/chris2011/netbeans/plugins/dotnetcore4netbeans/dependencies.svg";

    private final FileObject projectFile;

    /** @param projectFile null when it is missing */
    public DependenciesNode(FileObject projectFile) {
        super(Children.create(new DependenciesChildFactory(projectFile), true));
        this.projectFile = projectFile;
        setDisplayName(Bundle.LBL_Dependencies());
        setIconBaseWithExtension(IMAGE);
    }

    @Override
    public Action[] getActions(boolean context) {
        if (projectFile == null || projectFile.hasExt("vcxproj")) {
            return new Action[0];
        }
        return new Action[] {PackageManagerWindow.action(() -> projectFile, () -> List.of(projectFile)),
            action(Bundle.ACT_AddPackage(), this::addPackage),
            action(Bundle.ACT_AddReference(), this::addReference)};
    }

    static Action action(String name, Runnable run) {
        return new AbstractAction(name) {
            @Override
            public void actionPerformed(ActionEvent e) {
                run.run();
            }
        };
    }

    private void addPackage() {
        NotifyDescriptor.InputLine input = new NotifyDescriptor.InputLine(Bundle.LBL_Package(), Bundle.ACT_AddPackage());
        if (DialogDisplayer.getDefault().notify(input) == NotifyDescriptor.OK_OPTION && !input.getInputText().isBlank()) {
            dotnet(projectFile, Bundle.ACT_AddPackage(), "add", packageArguments(input.getInputText()));
        }
    }

    static List<String> packageArguments(String input) {
        String[] parts = input.strip().split("\\s*@\\s*", 2);
        List<String> result = new ArrayList<>(List.of("package", parts[0]));
        if (parts.length > 1 && !parts[1].isBlank()) {
            result.addAll(List.of("--version", parts[1]));
        }
        return result;
    }

    private void addReference() {
        File file = new FileChooserBuilder(DependenciesNode.class).setFilesOnly(true)
                .setDefaultWorkingDirectory(FileUtil.toFile(projectFile.getParent().getParent()))
                .addFileFilter(new javax.swing.filechooser.FileNameExtensionFilter(".NET", "csproj", "vbproj", "fsproj"))
                .showOpenDialog();
        if (file != null) {
            dotnet(projectFile, Bundle.ACT_AddReference(), "add", List.of("reference", file.getPath()));
        }
    }

    /** {@code dotnet add <project> package <name>} and the like. */
    static void dotnet(FileObject projectFile, String title, String verb, List<String> arguments) {
        File file = FileUtil.toFile(projectFile);
        List<String> command = new ArrayList<>(List.of(verb, file.getPath()));
        command.addAll(arguments);
        DotnetRun.start(projectFile.getName() + ": " + title.replace("...", ""), file.getParentFile(), command);
    }
}
