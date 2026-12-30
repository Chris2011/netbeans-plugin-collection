package io.github.chris2011.netbeans.plugins.android.layout;

import java.io.IOException;
import org.openide.filesystems.FileObject;
import org.openide.loaders.DataNode;
import org.openide.loaders.DataObjectExistsException;
import org.openide.loaders.MultiDataObject;
import org.openide.loaders.MultiFileLoader;
import org.openide.nodes.Children;
import org.openide.nodes.Node;

/** A layout of an Android app. */
public final class LayoutDataObject extends MultiDataObject {

    /** Only the name under which the editor is registered: the file itself stays text/xml. */
    static final String EDITOR_TYPE = "text/x-android-layout+xml";

    private static final long serialVersionUID = 1L;

    public LayoutDataObject(FileObject file, MultiFileLoader loader) throws DataObjectExistsException, IOException {
        super(file, loader);
        registerEditor(EDITOR_TYPE, true);
    }

    @Override
    protected int associateLookup() {
        return 1;
    }

    @Override
    protected Node createNodeDelegate() {
        DataNode node = new DataNode(this, Children.LEAF, getLookup());
        node.setIconBaseWithExtension("io/github/chris2011/netbeans/plugins/android/layout/layout.svg");
        return node;
    }
}
