package io.github.chris2011.netbeans.plugins.nbsshfs.ui;

import io.github.chris2011.netbeans.plugins.nbsshfs.project.RemoteProject;
import io.github.chris2011.netbeans.plugins.nbsshfs.project.RemoteProjectFactory;
import io.github.chris2011.netbeans.plugins.nbsshfs.internal.TempFileUtils;
import java.io.IOException;
import java.nio.file.Path;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.netbeans.api.project.FileOwnerQuery;
import org.netbeans.api.project.ui.OpenProjects;
import org.openide.filesystems.FileObject;
import org.openide.filesystems.FileSystem;
import org.openide.filesystems.FileUtil;

/** Creates and opens a RemoteProject in NetBeans' project system. */
final class ProjectOpener {

    private static final Logger LOG = Logger.getLogger(ProjectOpener.class.getName());

    private ProjectOpener() {}

    static void open(String username, String host, String remotePath) {
        try {
            FileObject fo = resolveProjectDir(username, host, remotePath);
            RemoteProject project = new RemoteProject(fo, remotePath, username, host);
            RemoteProjectFactory.register(project);
            FileOwnerQuery.markExternalOwner(fo, project,
                    FileOwnerQuery.EXTERNAL_ALGORITHM_TRANSIENT);
            OpenProjects.getDefault().open(new org.netbeans.api.project.Project[]{ project }, false);

            // Refresh .git if present so the versioning module detects it
            java.io.File localRoot = FileUtil.toFile(fo);
            if (localRoot != null) {
                java.io.File dotGit = new java.io.File(localRoot, ".git");
                if (dotGit.exists()) FileUtil.refreshFor(dotGit);
            }
        } catch (IOException | IllegalArgumentException ex) {
            LOG.log(Level.WARNING, "Failed to open project: " + remotePath, ex);
        }
    }

    private static FileObject resolveProjectDir(String username, String host,
                                                String remotePath) throws IOException {
        String appDir = "nb-sshfs/" + TempFileUtils.sanitizeHost(username, host);
        Path localRoot = TempFileUtils.stableDir(appDir, remotePath);
        java.io.File localRootFile = localRoot.toFile();
        FileUtil.refreshFor(localRootFile);
        FileObject fo = FileUtil.toFileObject(localRootFile);
        if (fo != null) return fo;

        // Fallback: in-memory filesystem (e.g. path cannot be represented locally)
        FileSystem mfs = FileUtil.createMemoryFileSystem();
        String name = "/".equals(remotePath) ? "root"
                : remotePath.substring(remotePath.lastIndexOf('/') + 1);
        String fsName = (name + "_" + host).replaceAll("[^a-zA-Z0-9._-]", "_");
        return mfs.getRoot().createFolder(fsName);
    }
}
