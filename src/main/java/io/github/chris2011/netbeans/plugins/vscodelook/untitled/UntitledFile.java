package io.github.chris2011.netbeans.plugins.vscodelook.untitled;

import io.github.chris2011.netbeans.plugins.vscodelook.common.FileIcons;
import java.awt.Image;
import java.io.File;
import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.Icon;
import javax.swing.text.Document;
import org.openide.cookies.SaveCookie;
import org.openide.filesystems.FileObject;
import org.openide.filesystems.FileUtil;
import org.openide.filesystems.MIMEResolver;
import org.openide.loaders.DataNode;
import org.openide.loaders.DataObject;
import org.openide.loaders.DataObjectExistsException;
import org.openide.loaders.MultiDataObject;
import org.openide.loaders.MultiFileLoader;
import org.openide.loaders.SaveAsCapable;
import org.openide.modules.Places;
import org.openide.nodes.Children;
import org.openide.nodes.Node;
import org.openide.util.ImageUtilities;
import org.openide.util.NbBundle.Messages;
import org.openide.util.RequestProcessor;

/**
 * A file without a name of its own, as VS Code's "New Untitled File" (SPEC.md 2zu): it lies in the folder "untitled" of
 * NetBeans' user directory, not in the cache or the temp folder, which others empty. The user never sees the file itself:
 * saving asks for a real one ({@link UntitledEditor}). The language chosen or found stays with it as an attribute.
 */
@MIMEResolver.ExtensionRegistration(displayName = "#LBL_Untitled", mimeType = UntitledFile.MIME, extension = UntitledFile.EXTENSION,
        position = 1)
@Messages("LBL_Untitled=Untitled Files of VS Code Look")
public final class UntitledFile extends MultiDataObject {

    static final String MIME = "text/x-vscodelook-untitled";
    /** Nobody else's: files with it are deleted when their editor closes. */
    static final String EXTENSION = "vscodelook-untitled";
    static final RequestProcessor RP = new RequestProcessor("VS Code Look untitled files", 1);
    private static final Logger LOG = Logger.getLogger(UntitledFile.class.getName());
    private static final String LANGUAGE = "vscodelook.language";

    private volatile Image icon;

    public UntitledFile(FileObject file, MultiFileLoader loader) throws DataObjectExistsException {
        super(file, loader);
        UntitledEditor editor = new UntitledEditor(this);
        getCookieSet().add(editor);
        getCookieSet().add((SaveCookie) editor::save); // always: Save asks for a name, though the text is safe already
        getCookieSet().assign(SaveAsCapable.class, editor);
    }

    static File folder() {
        return new File(Places.getUserDirectory(), "untitled");
    }

    /** A new empty one with the first free number. */
    static FileObject create(FileObject folder) throws IOException {
        int n = 1;
        while (folder.getFileObject("Untitled-" + n, EXTENSION) != null) {
            n++;
        }
        return folder.createData("Untitled-" + n, EXTENSION);
    }

    /** The name for the user; other files keep theirs. */
    public static String name(File f) {
        String end = "." + EXTENSION;
        return f.getName().endsWith(end) ? f.getName().substring(0, f.getName().length() - end.length()) : f.getName();
    }

    /** The MIME type found or chosen; null: none yet. */
    String language() {
        return (String) getPrimaryFile().getAttribute(LANGUAGE);
    }

    void setLanguage(String mime) {
        try {
            getPrimaryFile().setAttribute(LANGUAGE, mime);
        } catch (IOException ex) {
            LOG.log(Level.INFO, "The language of " + getName() + " is not kept", ex);
        }
        getLookup().lookup(UntitledEditor.class).setMIMEType(mime);
        findIcon();
    }

    /** The user has chosen the language of a document; of an untitled one it stays, and none is looked for any more. */
    public static void languageChosen(Document doc, String mime) {
        Object of = doc.getProperty(Document.StreamDescriptionProperty);
        if (of instanceof UntitledFile) {
            ((UntitledFile) of).setLanguage(mime);
        }
    }

    /** As files of its language have; asking for it takes a while. */
    private void findIcon() {
        String mime = language();
        RP.post(() -> {
            Icon of = FileIcons.of(mime == null ? "text/plain" : mime);
            if (of != null) {
                icon = ImageUtilities.icon2Image(of);
                ((Name) getNodeDelegate()).iconChanged();
            }
        });
    }

    @Override
    protected int associateLookup() {
        return 1;
    }

    @Override
    protected Node createNodeDelegate() {
        findIcon();
        return new Name(this);
    }

    private static final class Name extends DataNode {
        Name(UntitledFile file) {
            super(file, Children.LEAF, file.getLookup());
        }

        @Override
        public String getDisplayName() {
            return getDataObject().getPrimaryFile().getName();
        }

        @Override
        public Image getIcon(int type) {
            Image of = ((UntitledFile) getDataObject()).icon;
            return of == null ? super.getIcon(type) : of;
        }

        void iconChanged() {
            fireIconChange();
        }
    }

    /** Opens a new one in the window in use. */
    public static DataObject open() throws IOException {
        DataObject made = DataObject.find(create(FileUtil.createFolder(folder())));
        made.getLookup().lookup(UntitledEditor.class).open();
        return made;
    }
}
