package io.github.chris2011.netbeans.plugins.android.devices;

import java.awt.Image;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Comparator;
import java.util.List;
import javax.swing.Action;
import javax.swing.JFileChooser;
import org.openide.DialogDisplayer;
import org.openide.NotifyDescriptor;
import org.openide.cookies.OpenCookie;
import org.openide.filesystems.FileChooserBuilder;
import org.openide.filesystems.FileObject;
import org.openide.filesystems.FileUtil;
import org.openide.loaders.DataFolder;
import org.openide.loaders.DataObject;
import org.openide.nodes.AbstractNode;
import org.openide.nodes.ChildFactory;
import org.openide.nodes.Children;
import org.openide.nodes.Node;
import org.openide.util.NbBundle.Messages;

/** A file or folder of a device. */
@Messages({
    "CTL_Open=Open Copy", "CTL_Download=Download...", "CTL_Upload=Upload Files...", "CTL_NewFolder=New Folder...", "CTL_Refresh=Refresh",
    "CTL_Delete=Delete...",
    "LBL_FolderName=Name:", "LBL_DownloadInto=Download Into", "LBL_UploadTo=Upload",
    "# {0} - file", "MSG_Exists={0} exists already. Replace it?",
    "# {0} - file", "MSG_Delete={0} will be deleted on the device. This cannot be undone. Continue?",
    "# {0} - file", "MSG_Downloading=Downloading {0}", "# {0} - file", "MSG_Uploading=Uploading {0}", "# {0} - file", "MSG_Deleting=Deleting {0}",
    "# {0} - file", "MSG_Creating=Creating {0}",
    "# {0} - path", "# {1} - bytes", "# {2} - time", "HINT_File={0}, {1} bytes, {2}"
})
final class FileNode extends AbstractNode {

    private final DeviceFiles files;
    private final String path;
    private final Content content;
    /** Null for the folders that the window starts with: nothing deletes them. */
    private final Content parent;

    private FileNode(DeviceFiles files, String path, Content content, Content parent) {
        super(content == null ? Children.LEAF : Children.create(content, true));
        this.files = files;
        this.path = path;
        this.content = content;
        this.parent = parent;
        setIconBaseWithExtension("io/github/chris2011/netbeans/plugins/android/devices/file.svg");
    }

    static FileNode folder(DeviceFiles files, String path, String displayName) {
        FileNode node = new FileNode(files, path, new Content(files, path), null);
        node.setDisplayName(displayName);
        node.setShortDescription(path.isEmpty() ? "/" : path);
        return node;
    }

    private static FileNode of(DeviceFiles files, String folder, RemoteEntry entry, Content parent) {
        String path = folder + "/" + entry.name();
        FileNode node = new FileNode(files, path, entry.isFolder() ? new Content(files, path) : null, parent);
        node.setDisplayName(entry.name());
        node.setShortDescription(entry.isFolder() ? path : Bundle.HINT_File(path, entry.size(), entry.modified()));
        return node;
    }

    @Override
    public Image getIcon(int type) {
        return content == null ? super.getIcon(type) : DataFolder.findFolder(FileUtil.getConfigRoot()).getNodeDelegate().getIcon(type);
    }

    @Override
    public Image getOpenedIcon(int type) {
        return content == null ? super.getOpenedIcon(type) : DataFolder.findFolder(FileUtil.getConfigRoot()).getNodeDelegate().getOpenedIcon(type);
    }

    @Override
    public Action[] getActions(boolean context) {
        Action download = NodeAction.of(Bundle.CTL_Download(), !path.isEmpty(), this::download);
        Action delete = NodeAction.of(Bundle.CTL_Delete(), parent != null, this::delete);
        return content == null ? new Action[]{getPreferredAction(), download, null, delete} : new Action[]{
            NodeAction.of(Bundle.CTL_Refresh(), true, content::reload), null, download, NodeAction.of(Bundle.CTL_Upload(), true, this::upload),
            NodeAction.of(Bundle.CTL_NewFolder(), true, this::createFolder), null, delete};
    }

    @Override
    public Action getPreferredAction() {
        return content == null ? NodeAction.of(Bundle.CTL_Open(), true, this::open) : null;
    }

    private String fileName() {
        return DeviceFiles.localName(path.substring(path.lastIndexOf('/') + 1));
    }

    private void open() {
        DeviceTasks.run(Bundle.MSG_Downloading(fileName()), () -> {
            File copy = new File(Files.createTempDirectory("android-device").toFile(), fileName());
            files.download(path, false, copy);
            FileObject file = FileUtil.toFileObject(FileUtil.normalizeFile(copy));
            OpenCookie editor = file == null ? null : DataObject.find(file).getLookup().lookup(OpenCookie.class);
            if (editor != null) {
                editor.open();
            }
        }, () -> { });
    }

    private void download() {
        File folder = new FileChooserBuilder(FileNode.class.getName() + ".download").setDirectoriesOnly(true).setTitle(Bundle.LBL_DownloadInto()).showOpenDialog();
        if (folder == null) {
            return;
        }
        File target = new File(folder, fileName());
        if (!target.exists() || confirmed(Bundle.MSG_Exists(target.getName()))) {
            DeviceTasks.run(Bundle.MSG_Downloading(fileName()), () -> files.download(path, content != null, target), () -> { });
        }
    }

    private void upload() {
        JFileChooser chooser = new FileChooserBuilder(FileNode.class.getName() + ".upload").setTitle(Bundle.LBL_UploadTo()).createFileChooser();
        chooser.setMultiSelectionEnabled(true);
        chooser.setFileSelectionMode(JFileChooser.FILES_AND_DIRECTORIES);
        if (chooser.showOpenDialog(null) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        List<File> chosen = List.of(chooser.getSelectedFiles());
        DeviceTasks.run(Bundle.MSG_Uploading(chosen.get(0).getName()), () -> {
            List<String> present = files.list(path).stream().map(RemoteEntry::name).toList();
            for (File file : chosen) {
                if (!present.contains(file.getName()) || confirmed(Bundle.MSG_Exists(file.getName()))) {
                    files.upload(file, path);
                }
            }
        }, content::reload);
    }

    private void createFolder() {
        NotifyDescriptor.InputLine question = new NotifyDescriptor.InputLine(Bundle.LBL_FolderName(), Bundle.CTL_NewFolder().replace("...", ""));
        if (DialogDisplayer.getDefault().notify(question) == NotifyDescriptor.OK_OPTION && !question.getInputText().isBlank()) {
            String name = question.getInputText().strip();
            DeviceTasks.run(Bundle.MSG_Creating(name), () -> files.createFolder(path + "/" + name), content::reload);
        }
    }

    private void delete() {
        if (confirmed(Bundle.MSG_Delete(path))) {
            DeviceTasks.run(Bundle.MSG_Deleting(fileName()), () -> files.delete(path), parent::reload);
        }
    }

    private static boolean confirmed(String question) {
        return DialogDisplayer.getDefault().notify(new NotifyDescriptor.Confirmation(question, NotifyDescriptor.YES_NO_OPTION)) == NotifyDescriptor.YES_OPTION;
    }

    private static final class Content extends ChildFactory<RemoteEntry> {

        private final DeviceFiles files;
        private final String folder;

        Content(DeviceFiles files, String folder) {
            this.files = files;
            this.folder = folder;
        }

        void reload() {
            refresh(false);
        }

        @Override
        protected boolean createKeys(List<RemoteEntry> toPopulate) {
            try {
                files.list(folder).stream().sorted(Comparator.comparing(RemoteEntry::isFolder).reversed()
                        .thenComparing(RemoteEntry::name, String.CASE_INSENSITIVE_ORDER)).forEach(toPopulate::add);
            } catch (IOException ex) {
                toPopulate.add(new RemoteEntry('?', 0, "", ex.getMessage()));
            }
            return true;
        }

        @Override
        protected Node createNodeForKey(RemoteEntry entry) {
            if (entry.type() == '?') { // the reason why there is nothing to see
                AbstractNode message = new AbstractNode(Children.LEAF);
                message.setDisplayName(entry.name());
                return message;
            }
            return of(files, folder, entry, this);
        }
    }
}
