package io.github.chris2011.netbeans.plugins.ftp.client.transfer.upload;

import io.github.chris2011.netbeans.plugins.ftp.client.remote.FtpFile;

import io.github.chris2011.netbeans.plugins.ftp.client.remote.RemoteClient;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * One local file or folder of an upload together with the state of its remote counterpart.
 * Children are read lazily from the local disk; their remote state is filled in by
 * {@link UploadComparator}.
 */
final class UploadItem {

    enum Status {
        CHECKING("checking …"),
        MISSING("missing"),
        INCOMPLETE("incomplete"),
        DIFFERENT("different"),
        COMPLETE("transferred"),
        FAILED("error");

        final String label;

        Status(String label) {
            this.label = label;
        }
    }

    private static final Comparator<File> LOCAL_ORDER = Comparator
        .comparing((File f) -> !f.isDirectory())
        .thenComparing(File::getName, String.CASE_INSENSITIVE_ORDER);

    final File local;
    final String name;
    final String remotePath;
    final boolean directory;
    final UploadItem parent;

    private List<UploadItem> children;
    /** guards the comparison (kept separate from the children monitor so the EDT never waits for the server) */
    final Object compareLock = new Object();

    volatile Status status = Status.CHECKING;
    /** remote counterpart exists (for directories: remote directory exists) */
    volatile boolean remoteExists;
    volatile long remoteSize = -1;
    /** directory whose direct children got their remote state */
    volatile boolean compared;
    volatile boolean selected = true;
    /** user changed the checkbox - do not apply defaults anymore */
    volatile boolean userSet;
    volatile String detail;

    /** Virtual root representing the remote target directory. */
    static UploadItem createRoot(String remoteDir, List<File> selectedFiles) {
        UploadItem root = new UploadItem(null, remoteDir, remoteDir, true, null);
        root.remoteExists = true;
        List<UploadItem> kids = new ArrayList<>();
        List<File> sorted = new ArrayList<>(selectedFiles);
        sorted.sort(LOCAL_ORDER);
        for (File f : sorted) {
            kids.add(new UploadItem(f, f.getName(), RemoteClient.childPath(remoteDir, f.getName()), f.isDirectory(), root));
        }
        root.children = kids;
        return root;
    }

    private UploadItem(File local, String name, String remotePath, boolean directory, UploadItem parent) {
        this.local = local;
        this.name = name;
        this.remotePath = remotePath;
        this.directory = directory;
        this.parent = parent;
        if (parent != null && parent.compared && !parent.remoteExists) {
            // Everything below a missing folder is missing as well - no server request needed
            markMissing();
            selected = parent.selected;
        }
    }

    boolean isRoot() {
        return parent == null;
    }

    long localSize() {
        return local == null || directory ? 0 : local.length();
    }

    synchronized boolean childrenLoaded() {
        return children != null;
    }

    synchronized List<UploadItem> children() {
        if (children == null) {
            if (!directory || local == null) {
                children = Collections.emptyList();
            } else {
                File[] files = local.listFiles();
                if (files == null) {
                    children = Collections.emptyList();
                } else {
                    Arrays.sort(files, LOCAL_ORDER);
                    List<UploadItem> list = new ArrayList<>(files.length);
                    for (File f : files) {
                        list.add(new UploadItem(f, f.getName(), RemoteClient.childPath(remotePath, f.getName()),
                            f.isDirectory(), this));
                    }
                    children = list;
                }
            }
        }
        return children;
    }

    void markMissing() {
        remoteExists = false;
        remoteSize = -1;
        status = Status.MISSING;
        if (directory) {
            compared = true;
        }
    }

    /**
     * Applies the remote counterpart (null = does not exist) to this item.
     */
    void applyRemote(FtpFile remote) {
        if (remote == null) {
            markMissing();
        } else if (directory) {
            if (remote.isDirectory()) {
                remoteExists = true;
                status = Status.CHECKING;
            } else {
                remoteExists = false;
                status = Status.DIFFERENT;
                detail = "a file with this name exists on the server";
            }
        } else if (remote.isDirectory()) {
            remoteExists = false;
            status = Status.DIFFERENT;
            detail = "a folder with this name exists on the server";
        } else {
            remoteExists = true;
            remoteSize = remote.getSize();
            long localSize = localSize();
            if (remoteSize == localSize) {
                status = Status.COMPLETE;
            } else if (remoteSize < localSize) {
                status = Status.INCOMPLETE;
                detail = remoteSize + " of " + localSize + " bytes";
            } else {
                status = Status.DIFFERENT;
                detail = "the file on the server is larger";
            }
        }
        applyDefaultSelection();
    }

    /**
     * Pre-selects missing and incomplete content unless the user decided otherwise.
     */
    void applyDefaultSelection() {
        if (userSet) {
            return;
        }
        boolean parentSelected = parent == null || parent.isRoot() || parent.selected;
        selected = parentSelected && defaultSelected();
    }

    boolean defaultSelected() {
        return switch (status) {
            case MISSING, INCOMPLETE, CHECKING -> true;
            default -> false;
        };
    }

    /**
     * Recomputes the status of a directory from its children.
     *
     * @return true if the status changed
     */
    boolean recomputeDirectoryStatus() {
        if (!directory || isRoot() || status == Status.DIFFERENT && !remoteExists) {
            return false;
        }
        Status old = status;
        if (!remoteExists) {
            status = Status.MISSING;
        } else if (!compared) {
            status = Status.CHECKING;
        } else {
            boolean checking = false;
            boolean missing = false;
            boolean different = false;
            boolean failed = false;
            for (UploadItem kid : children()) {
                switch (kid.status) {
                    case CHECKING -> checking = true;
                    case MISSING, INCOMPLETE -> missing = true;
                    case DIFFERENT -> different = true;
                    case FAILED -> failed = true;
                    default -> {
                    }
                }
            }
            if (failed) {
                status = Status.FAILED;
            } else if (checking) {
                status = Status.CHECKING;
            } else if (missing) {
                status = Status.INCOMPLETE;
            } else if (different) {
                status = Status.DIFFERENT;
            } else {
                status = Status.COMPLETE;
            }
        }
        if (old != status) {
            applyDefaultSelection();
            return true;
        }
        return false;
    }

    /**
     * User toggled the checkbox: switching on re-applies the defaults below, off deselects all.
     */
    void setSelectedByUser(boolean value) {
        userSet = true;
        selected = value;
        if (directory && childrenLoaded()) {
            for (UploadItem kid : children()) {
                kid.userSet = false;
                kid.selected = value && kid.defaultSelected();
                if (kid.directory) {
                    kid.propagateDefaults(value);
                }
            }
        }
    }

    private void propagateDefaults(boolean parentOn) {
        if (!childrenLoaded()) {
            return;
        }
        for (UploadItem kid : children()) {
            kid.userSet = false;
            kid.selected = parentOn && selected && kid.defaultSelected();
            if (kid.directory) {
                kid.propagateDefaults(parentOn && selected);
            }
        }
    }

    String statusText() {
        String d = detail;
        if (status == Status.INCOMPLETE && directory) {
            return "partially transferred";
        }
        return d == null || d.isEmpty() ? status.label : status.label + " (" + d + ")";
    }

    @Override
    public String toString() {
        return name;
    }
}
