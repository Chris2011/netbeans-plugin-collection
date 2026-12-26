package io.github.chris2011.netbeans.plugins.breadcrumbexplorer.utils;

import java.io.File;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.netbeans.api.project.FileOwnerQuery;
import org.netbeans.api.project.Project;
import org.openide.filesystems.FileObject;
import org.openide.filesystems.FileUtil;
import org.openide.util.Utilities;

/**
 *
 * @author Chris
 */
public class PathUtils {

    /**
     * Returns true if the given FileObject lives inside a JAR/ZIP archive.
     */
    public static boolean isInsideArchive(FileObject fileObject) {
        return FileUtil.getArchiveFile(fileObject) != null;
    }

    /**
     * For a FileObject inside a JAR, returns a display path like:
     *   mylib.jar!/com/example/Foo.java
     * The JAR filename is prefixed so the user knows the source.
     */
    public static String getArchiveDisplayPath(FileObject fileObject) {
        FileObject archiveFile = FileUtil.getArchiveFile(fileObject);
        if (archiveFile == null) {
            return fileObject.getPath();
        }
        String jarName = archiveFile.getNameExt();            // e.g. "mylib.jar"
        String pathInsideJar = fileObject.getPath();         // e.g. "com/example/Foo.java"
        return jarName + "!/" + pathInsideJar;
    }

    /**
     * Returns true if the given FileObject is a remote (HTTP/HTTPS) resource.
     */
    public static boolean isRemote(FileObject fileObject) {
        try {
            String protocol = fileObject.toURL().getProtocol();
            return "http".equals(protocol) || "https".equals(protocol);
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Returns the full URL string for a remote FileObject, e.g. "https://example.com/foo.js"
     */
    public static String getRemoteUrl(FileObject fileObject) {
        try {
            return fileObject.toURL().toExternalForm();
        } catch (Exception e) {
            return fileObject.getPath();
        }
    }

    public static String getRelativeProjectPath(FileObject fileObject) {
        // Remote files (HTTP/HTTPS links) — return full URL
        if (isRemote(fileObject)) {
            return getRemoteUrl(fileObject);
        }

        // Files inside a JAR/ZIP archive
        if (isInsideArchive(fileObject)) {
            return getArchiveDisplayPath(fileObject);
        }

        Project project = FileOwnerQuery.getOwner(fileObject);

        if (project == null) {
            return fileObject.getPath();
        }
        
//        java.lang.StringIndexOutOfBoundsException: Range [40, 20) out of bounds for length 20
//	at java.base/jdk.internal.util.Preconditions$1.apply(Preconditions.java:55)
//	at java.base/jdk.internal.util.Preconditions$1.apply(Preconditions.java:52)
//	at java.base/jdk.internal.util.Preconditions$4.apply(Preconditions.java:213)
//	at java.base/jdk.internal.util.Preconditions$4.apply(Preconditions.java:210)
//	at java.base/jdk.internal.util.Preconditions.outOfBounds(Preconditions.java:98)
//	at java.base/jdk.internal.util.Preconditions.outOfBoundsCheckFromToIndex(Preconditions.java:112)
//	at java.base/jdk.internal.util.Preconditions.checkFromToIndex(Preconditions.java:349)
//	at java.base/java.lang.String.checkBoundsBeginEnd(String.java:4950)
//	at java.base/java.lang.String.substring(String.java:2912)
//	at java.base/java.lang.String.substring(String.java:2885)
//	at io.github.chris2011.netbeans.plugins.breadcrumbexplorer.utils.PathUtils.getRelativeProjectPath(PathUtils.java:28)
//	at io.github.chris2011.netbeans.plugins.breadcrumbexplorer.BreadcrumbExplorerComponent.createPathStructure(BreadcrumbExplorerComponent.java:145)
//	at io.github.chris2011.netbeans.plugins.breadcrumbexplorer.BreadcrumbExplorerComponent.initUI(BreadcrumbExplorerComponent.java:109)
//	at io.github.chris2011.netbeans.plugins.breadcrumbexplorer.BreadcrumbExplorerComponent.<init>(BreadcrumbExplorerComponent.java:72)
//	at io.github.chris2011.netbeans.plugins.breadcrumbexplorer.BreadcrumbExplorerSideBarFactory.createSideBar(BreadcrumbExplorerSideBarFactory.java:20)
//	at org.netbeans.modules.editor.impl.CustomizableSideBar.createSideBarsMap(CustomizableSideBar.java:404)
//	at org.netbeans.modules.editor.impl.CustomizableSideBar.getSideBarsInternal(CustomizableSideBar.java:180)
//	at org.netbeans.modules.editor.impl.CustomizableSideBar.getSideBars(CustomizableSideBar.java:143)
//	at org.netbeans.modules.editor.NbEditorUI.createExtComponent(NbEditorUI.java:263)
//	at org.netbeans.editor.EditorUI.getExtComponent(EditorUI.java:934)
//	at org.netbeans.modules.editor.NbEditorDocument.createEditor(NbEditorDocument.java:176)
//	at org.openide.text.CloneableEditorInitializer.initCustomEditor(CloneableEditorInitializer.java:511)
//	at org.openide.text.CloneableEditorInitializer.initCustomEditorAndDecorationsInEDT(CloneableEditorInitializer.java:573)
//[catch] at org.openide.text.CloneableEditorInitializer.run(CloneableEditorInitializer.java:321)
//	at org.openide.text.CloneableEditorInitializer.processPendingEDTRequests(CloneableEditorInitializer.java:135)
//	at org.openide.text.CloneableEditorInitializer$1.run(CloneableEditorInitializer.java:84)
//	at org.netbeans.core.windows.WindowManagerImpl$Exclusive$1.run(WindowManagerImpl.java:1602)
//	at org.netbeans.modules.openide.util.GlobalLookup.execute(GlobalLookup.java:45)
//	at org.openide.util.lookup.Lookups.executeWith(Lookups.java:287)
//	at org.netbeans.modules.openide.util.NbMutexEventProvider$Event.lambda$doEventRequest$1(NbMutexEventProvider.java:112)
//	at java.desktop/java.awt.event.InvocationEvent.dispatch(InvocationEvent.java:318)
//	at java.desktop/java.awt.EventQueue.dispatchEventImpl(EventQueue.java:723)
//	at java.desktop/java.awt.EventQueue.dispatchEvent(EventQueue.java:702)
//	at org.netbeans.core.TimableEventQueue.dispatchEvent(TimableEventQueue.java:136)
//	at java.desktop/java.awt.EventDispatchThread.pumpOneEventForFilters(EventDispatchThread.java:203)
//	at java.desktop/java.awt.EventDispatchThread.pumpEventsForFilter(EventDispatchThread.java:124)
//	at java.desktop/java.awt.EventDispatchThread.pumpEventsForHierarchy(EventDispatchThread.java:113)
//	at java.desktop/java.awt.EventDispatchThread.pumpEvents(EventDispatchThread.java:109)
//	at java.desktop/java.awt.EventDispatchThread.pumpEvents(EventDispatchThread.java:101)
//	at java.desktop/java.awt.EventDispatchThread.run(EventDispatchThread.java:90)


        String filePath = fileObject.getPath();
        FileObject projectParent = project.getProjectDirectory().getParent();

        if (projectParent == null) {
            return filePath;
        }

        String projectParentPath = projectParent.getPath() + "/";

        if (filePath.startsWith(projectParentPath)) {
            return filePath.substring(projectParentPath.length());
        }

        return filePath;
    }

    public static List<String> getAbsoluteFolderPath(List<String> nameList, FileObject fileObject) {
        // For files inside a JAR, we cannot navigate real folders — return the
        // JAR file's parent directory for each segment so clicks still work on disk.
        if (isInsideArchive(fileObject)) {
            FileObject archiveFile = FileUtil.getArchiveFile(fileObject);
            List<String> folders = new ArrayList<>();
            if (archiveFile != null) {
                File jarFile = FileUtil.toFile(archiveFile);
                // Build paths: first segment = JAR parent dir, then JAR itself,
                // then virtual segments inside the JAR (shown but not navigable).
                String jarParent = jarFile != null ? jarFile.getParentFile().getAbsolutePath() : archiveFile.getParent().getPath();
                String jarPath   = jarFile != null ? jarFile.getAbsolutePath() : archiveFile.getPath();
                for (int i = 0; i < nameList.size(); i++) {
                    String segment = nameList.get(i);
                    if (segment.endsWith(".jar") || segment.endsWith(".zip")) {
                        folders.add(jarPath);
                    } else if (i == 0) {
                        folders.add(jarParent);
                    } else {
                        // Virtual path inside JAR — reuse jarPath so clicks open containing folder
                        folders.add(jarPath);
                    }
                }
            }
            return folders;
        }

        Project project = FileOwnerQuery.getOwner(fileObject);
        List<String> folders = new ArrayList<>();

        StringBuilder absolutePath = new StringBuilder("");

        if (project == null) {
            // Use the FileObject's actual path directly to avoid drive-letter reconstruction bugs.
            // Build each breadcrumb segment from the real filesystem path.
            String realPath = FileUtil.toFile(fileObject) != null
                    ? FileUtil.toFile(fileObject).getAbsolutePath()
                    : fileObject.getPath().replace("/", File.separator);
            // Split the real path into segments to get cumulative folder paths
            String[] realParts = realPath.replace("\\", "/").split("/");
            StringBuilder cumulative = new StringBuilder();
            for (int i = 0; i < realParts.length; i++) {
                if (i == 0 && realParts[i].endsWith(":")) {
                    // Windows drive letter: "G:" → use "G:\" as the root path
                    cumulative.append(realParts[i]).append(File.separator);
                } else {
                    if (cumulative.length() > 0 && !cumulative.toString().endsWith(File.separator)) {
                        cumulative.append(File.separator);
                    }
                    cumulative.append(realParts[i]);
                }
                folders.add(cumulative.toString());
            }
            return folders;
        }

        absolutePath = new StringBuilder(project.getProjectDirectory().getParent().getPath());

        for (String folder : nameList) {
            absolutePath.append(File.separator).append(folder);
            folders.add(absolutePath.toString());
        }

        return folders;
    }

    public static String getRelativeFolderPath(String absolutePath, FileObject fileObject) {
        Project project = FileOwnerQuery.getOwner(fileObject);

        if (project == null) {
            // Remove the drive letter if present (Windows)
            if (absolutePath.length() > 2 && absolutePath.charAt(1) == ':') {
                absolutePath = absolutePath.substring(2);
            }

            // Ensure the path starts with a single '/'
            if (!absolutePath.startsWith("/")) {
                absolutePath = "/" + absolutePath;
            }

            return absolutePath;
        }

        String projectPath = project.getProjectDirectory().getPath();

        if (absolutePath.startsWith(projectPath)) {
            return File.separator + absolutePath.substring(projectPath.length());
        }

        return absolutePath;
    }

    public static List<String> splitPath(String pathString) {
        if (pathString == null) {
            return Arrays.asList("".split(""));
        }

        // JAR display path: "mylib.jar!/com/example/Foo.java"
        // Split into: ["mylib.jar", "com", "example", "Foo.java"]
        if (pathString.contains("!/")) {
            int sep = pathString.indexOf("!/");
            String jarName = pathString.substring(0, sep);         // "mylib.jar"
            String insideJar = pathString.substring(sep + 2);     // "com/example/Foo.java"
            List<String> parts = new ArrayList<>();
            parts.add(jarName);
            if (!insideJar.isEmpty()) {
                parts.addAll(Arrays.asList(insideJar.split("/")));
            }
            return parts;
        }

        // Normalize separators to forward-slash before splitting
        String normalized = pathString.replace("\\", "/");

        // On Windows, handle drive letter: "G:/Meine Ablage/foo.txt"
        // → first segment should be "G:" (the drive), not an empty string
        if (Utilities.isWindows() && normalized.length() >= 2 && normalized.charAt(1) == ':') {
            String drive = normalized.substring(0, 2); // "G:"
            String rest = normalized.length() > 3 ? normalized.substring(3) : ""; // skip "G:/"
            List<String> parts = new ArrayList<>();
            parts.add(drive);
            if (!rest.isEmpty()) {
                parts.addAll(Arrays.asList(rest.split("/")));
            }
            return parts;
        }

        return Arrays.asList(normalized.split("/"));
    }
}
