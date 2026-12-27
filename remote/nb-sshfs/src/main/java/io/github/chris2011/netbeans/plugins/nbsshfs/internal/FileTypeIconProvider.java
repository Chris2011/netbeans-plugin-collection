package io.github.chris2011.netbeans.plugins.nbsshfs.internal;

import java.awt.Image;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.Icon;
import org.openide.filesystems.FileObject;
import org.openide.filesystems.FileSystem;
import org.openide.filesystems.FileUtil;
import org.openide.loaders.DataObject;
import org.openide.util.ImageUtilities;

public final class FileTypeIconProvider {

    private static final Logger LOG = Logger.getLogger(FileTypeIconProvider.class.getName());

    private static volatile FileSystem iconFs;
    private static final ConcurrentHashMap<String, Image> cache = new ConcurrentHashMap<>();

    private FileTypeIconProvider() {}

    public static Image getImage(String filename) {
        if (filename == null || filename.isEmpty()) return defaultImage();
        return cache.computeIfAbsent(filename, FileTypeIconProvider::resolve);
    }

    public static Icon getIcon(String filename) {
        Image img = getImage(filename);
        return img != null ? ImageUtilities.image2Icon(img) : null;
    }

    private static Image resolve(String filename) {
        try {
            FileSystem fs   = iconFs();
            FileObject root = fs.getRoot();
            FileObject fo   = root.getFileObject(filename);
            if (fo == null) fo = root.createData(filename);
            Image icon = DataObject.find(fo)
                    .getNodeDelegate().getIcon(java.beans.BeanInfo.ICON_COLOR_16x16);
            if (icon != null) return icon;
        } catch (Exception ex) {
            LOG.log(Level.FINE, "DataObject icon lookup failed for: " + filename, ex);
        }
        return fallback(PathUtils.extension(filename));
    }

    private static Image fallback(String ext) {
        switch (ext) {
            case "java":  return load("org/netbeans/modules/java/resources/class.gif");
            case "js":    return load("org/netbeans/modules/javascript2/editor/resources/javascript_16.png");
            case "html":
            case "htm":   return load("org/netbeans/modules/html/resources/html.gif");
            case "css":   return load("org/netbeans/modules/css/visual/resources/style_sheet_16.png");
            case "xml":   return load("org/netbeans/modules/xml/resources/xmlObject.gif");
            case "json":  return load("org/netbeans/modules/javascript2/editor/resources/json_16.png");
            case "txt":   return load("org/openide/loaders/text.gif");
            case "png": case "jpg": case "jpeg": case "gif": case "bmp":
                          return load("org/openide/loaders/image.gif");
            default:      return load("org/openide/loaders/unknown.gif");
        }
    }

    private static Image load(String path) {
        Image img = ImageUtilities.loadImage(path, false);
        return img != null ? img : defaultImage();
    }

    private static Image defaultImage() {
        return ImageUtilities.loadImage("org/openide/loaders/defaultNode.gif", false);
    }

    private static synchronized FileSystem iconFs() throws java.io.IOException {
        if (iconFs == null) iconFs = FileUtil.createMemoryFileSystem();
        return iconFs;
    }
}
