package io.github.chris2011.netbeans.plugins.android.layout;

import java.io.IOException;
import org.openide.filesystems.FileObject;
import org.openide.loaders.DataObject;
import org.openide.loaders.MultiDataObject;
import org.openide.loaders.UniFileLoader;
import org.openide.util.NbBundle.Messages;

/**
 * Takes the XML files in res/layout, or res/layout-land and the like, before the loader for all XML files gets them. A file type
 * of their own is not possible: NetBeans asks a MIMEResolver in Java only for files that no declared one knows.
 */
@Messages("LBL_LayoutLoader=Android Layouts")
@DataObject.Registration(mimeType = "text/xml", displayName = "#LBL_LayoutLoader", position = 50)
public final class LayoutLoader extends UniFileLoader {

    private static final long serialVersionUID = 1L;

    public LayoutLoader() {
        super(LayoutDataObject.class.getName());
    }

    @Override
    protected String defaultDisplayName() {
        return Bundle.LBL_LayoutLoader();
    }

    @Override
    protected String actionsContext() {
        return "Loaders/text/xml/Actions/";
    }

    @Override
    protected FileObject findPrimaryFile(FileObject file) {
        FileObject folder = file.getParent();
        boolean layout = file.isData() && file.hasExt("xml") && folder != null
                && (folder.getNameExt().equals("layout") || folder.getNameExt().startsWith("layout-"))
                && folder.getParent() != null && folder.getParent().getNameExt().equals("res"); // others have XML files in a folder "layout" too
        return layout ? file : null;
    }

    @Override
    protected MultiDataObject createMultiObject(FileObject file) throws IOException {
        return new LayoutDataObject(file, this);
    }
}
