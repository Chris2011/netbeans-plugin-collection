package io.github.chris2011.netbeans.plugins.nbsshfs.icons;

import io.github.chris2011.netbeans.plugins.nbsshfs.internal.FileTypeIconProvider;
import java.awt.Image;
import javax.swing.ImageIcon;
import org.openide.util.ImageUtilities;

public final class RemoteIcons {

    public static final String ICON_PATH =
            "io/github/chris2011/netbeans/plugins/nbsshfs/remote.png";

    private static volatile Image folderClosed;
    private static volatile Image folderOpen;

    private RemoteIcons() {}

    public static Image getFolderImage(boolean open) {
        if (open) {
            if (folderOpen == null)
                folderOpen = ImageUtilities.loadImage(
                        "org/netbeans/swing/plaf/resources/hidpi-folder-open.png", false);
            return folderOpen;
        }
        if (folderClosed == null)
            folderClosed = ImageUtilities.loadImage(
                    "org/netbeans/swing/plaf/resources/hidpi-folder-closed.png", false);
        return folderClosed;
    }

    public static Image getProjectIcon() {
        return ImageUtilities.mergeImages(getFolderImage(false),
                ImageUtilities.loadImage(ICON_PATH, false), 0, 0);
    }

    public static ImageIcon getNotificationIcon() {
        return ImageUtilities.loadImageIcon(ICON_PATH, false);
    }

    public static Image getFileIconByName(String filename) {
        return FileTypeIconProvider.getImage(filename);
    }
}
