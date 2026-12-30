package io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.solution.nodes;

import io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.cli.DotnetActions;
import io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.project.csharp.nodes.DependenciesNode.DependenciesNode;
import io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.solution.SolutionParser;
import java.awt.Image;
import java.awt.event.ActionEvent;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.swing.Action;
import org.netbeans.api.annotations.common.StaticResource;
import org.netbeans.api.project.Project;
import org.netbeans.api.project.ProjectManager;
import org.netbeans.api.project.ui.OpenProjects;
import org.netbeans.spi.project.ui.support.CommonProjectActions;
import org.openide.filesystems.FileObject;
import org.openide.loaders.DataObject;
import org.openide.nodes.AbstractNode;
import org.openide.nodes.ChildFactory;
import org.openide.nodes.Children;
import org.openide.nodes.Node;
import org.openide.util.Exceptions;
import org.openide.util.ImageUtilities;
import org.openide.util.lookup.Lookups;

/**
 * Visual Studio-like Project node within a Solution.
 */
public class SolutionProjectNode extends AbstractNode {

    @StaticResource
    public static final String CSPROJ_ICON = "io/github/chris2011/netbeans/plugins/dotnetcore4netbeans/csproj.svg";
    @StaticResource
    public static final String FSPROJ_ICON = "io/github/chris2011/netbeans/plugins/dotnetcore4netbeans/fsproj.svg";
    @StaticResource
    public static final String DOCPROJ_ICON = "io/github/chris2011/netbeans/plugins/dotnetcore4netbeans/docproj.svg";
    @StaticResource
    public static final String VBPROJ_ICON = "io/github/chris2011/netbeans/plugins/dotnetcore4netbeans/vbproj.svg";
    @StaticResource
    public static final String VCXPROJ_ICON = "io/github/chris2011/netbeans/plugins/dotnetcore4netbeans/vcxproj.svg";

    private final SolutionParser.ProjectInfo projectInfo;
    private final String projectExtension;

    public SolutionProjectNode(SolutionParser.ProjectInfo projectInfo) {
        super(Children.create(new ProjectChildrenFactory(projectInfo), true), Lookups.singleton(projectInfo));
        this.projectInfo = projectInfo;
        this.projectExtension = determineProjectExtension(projectInfo);
        setDisplayName(projectInfo.getName());
        setShortDescription(buildShortDescription(projectInfo));
    }

    @Override
    public Image getIcon(int type) {
        return ImageUtilities.loadImage(resolveProjectIcon(), true);
    }

    @Override
    public Image getOpenedIcon(int type) {
        return getIcon(type);
    }

    @Override
    public Action[] getActions(boolean context) {
        List<Action> actions = new ArrayList<>();
        actions.add(new OpenProjectAction());
        actions.add(null);
        actions.add(CommonProjectActions.newFileAction());
        actions.add(null);
        actions.addAll(DotnetActions.menu(projectInfo::getProjectFile));
        actions.add(null);
        actions.add(CommonProjectActions.copyProjectAction());
        actions.add(CommonProjectActions.deleteProjectAction());
        actions.add(null);
        actions.add(CommonProjectActions.closeProjectAction());
        return actions.toArray(new Action[0]);
    }

    @Override
    public boolean canRename() {
        return false;
    }

    @Override
    public Action getPreferredAction() {
        return new OpenProjectAction();
    }

    public SolutionParser.ProjectInfo getProjectInfo() {
        return projectInfo;
    }

    /**
     * Action to open the subproject in NetBeans
     */
    private class OpenProjectAction extends javax.swing.AbstractAction {

        public OpenProjectAction() {
            super("Open Project");
        }

        @Override
        public void actionPerformed(ActionEvent e) {
            FileObject projectFile = projectInfo.getProjectFile();
            if (projectFile == null || !projectFile.isValid()) {
                return;
            }

            try {
                // Get the project directory (parent of the .csproj file)
                FileObject projectDir = projectFile.getParent();

                // Try to find the project
                Project project = ProjectManager.getDefault().findProject(projectDir);

                if (project != null) {
                    // Open the project
                    OpenProjects.getDefault().open(new Project[]{project}, false);
                }
            } catch (IOException | IllegalArgumentException ex) {
                Exceptions.printStackTrace(ex);
            }
        }
    }

    /**
     * Factory for creating child nodes of a project.
     */
    private static class ProjectChildrenFactory extends ChildFactory<Object> {

        private static final String DEPENDENCIES_KEY = "#DEPENDENCIES";
        private static final Comparator<FileObject> FILE_OBJECT_COMPARATOR = new Comparator<FileObject>() {
            @Override
            public int compare(FileObject o1, FileObject o2) {
                return o1.getNameExt().compareToIgnoreCase(o2.getNameExt());
            }
        };
        private static final Set<String> SKIPPED_DIRECTORIES = new HashSet<>(Arrays.asList(
            "bin", "obj", "node_modules", "packages", "target", ".vs", ".git"
        ));
        private static final Set<String> SKIPPED_FILE_EXTENSIONS = new HashSet<>(Arrays.asList(
            "user", "cache"
        ));

        private final SolutionParser.ProjectInfo projectInfo;

        ProjectChildrenFactory(SolutionParser.ProjectInfo projectInfo) {
            this.projectInfo = projectInfo;
        }

        @Override
        protected boolean createKeys(List<Object> toPopulate) {
            toPopulate.add(DEPENDENCIES_KEY);

            FileObject projectDir = getProjectDirectory();
            if (projectDir != null) {
                List<FileObject> folders = new ArrayList<>();
                List<FileObject> files = new ArrayList<>();

                for (FileObject child : projectDir.getChildren()) {
                    if (!shouldInclude(child)) {
                        continue;
                    }

                    if (child.isFolder()) {
                        folders.add(child);
                    } else {
                        files.add(child);
                    }
                }

                Collections.sort(folders, FILE_OBJECT_COMPARATOR);
                Collections.sort(files, FILE_OBJECT_COMPARATOR);

                toPopulate.addAll(folders);
                toPopulate.addAll(files);
            }

            return true;
        }

        @Override
        protected Node createNodeForKey(Object key) {
            if (DEPENDENCIES_KEY.equals(key)) {
                return new DependenciesNode(projectInfo.getProjectFile());
            }

            if (key instanceof FileObject) {
                FileObject fo = (FileObject) key;
                if (fo.isFolder()) {
                    return new DirectoryNode(fo);
                }

                try {
                    DataObject dataObject = DataObject.find(fo);
                    return dataObject.getNodeDelegate();
                } catch (Exception e) {
                    Exceptions.printStackTrace(e);
                }
            }

            return null;
        }

        private FileObject getProjectDirectory() {
            FileObject projectFile = projectInfo.getProjectFile();
            return projectFile != null ? projectFile.getParent() : null;
        }

        private boolean shouldInclude(FileObject child) {
            if (child == null || !child.isValid()) {
                return false;
            }

            if (child.isFolder()) {
                String name = child.getName();
                String normalized = name.toLowerCase();
                if (SKIPPED_DIRECTORIES.contains(normalized)) {
                    return false;
                }
                return !name.startsWith(".");
            }

            String ext = child.getExt();
            if (ext != null && SKIPPED_FILE_EXTENSIONS.contains(ext.toLowerCase())) {
                return false;
            }

            return true;
        }
    }

    private static String determineProjectExtension(SolutionParser.ProjectInfo projectInfo) {
        FileObject projectFile = projectInfo.getProjectFile();
        if (projectFile != null) {
            String ext = projectFile.getExt();
            if (ext != null) {
                return ext.toLowerCase();
            }
        }

        String relativePath = projectInfo.getRelativePath();
        if (relativePath != null) {
            int dotIndex = relativePath.lastIndexOf('.');
            if (dotIndex >= 0 && dotIndex < relativePath.length() - 1) {
                return relativePath.substring(dotIndex + 1).toLowerCase();
            }
        }

        return "";
    }

    private String buildShortDescription(SolutionParser.ProjectInfo projectInfo) {
        FileObject projectFile = projectInfo.getProjectFile();
        String location = projectFile != null ? projectFile.getPath() : projectInfo.getRelativePath();
        String typeLabel = projectExtension.isEmpty() ? "Project" : ("." + projectExtension + " project");
        if (location == null || location.isEmpty()) {
            return typeLabel;
        }
        return typeLabel + ": " + location;
    }

    private String resolveProjectIcon() {
        if ("fsproj".equals(projectExtension)) {
            return FSPROJ_ICON;
        }

        if ("vbproj".equals(projectExtension)) {
            return VBPROJ_ICON;
        }

        if ("docproj".equals(projectExtension)) {
            return DOCPROJ_ICON;
        }

        if ("vcxproj".equals(projectExtension)) {
            return VCXPROJ_ICON;
        }

        return CSPROJ_ICON;
    }
}
