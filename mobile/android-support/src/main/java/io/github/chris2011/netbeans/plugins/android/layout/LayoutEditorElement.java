package io.github.chris2011.netbeans.plugins.android.layout;

import io.github.chris2011.netbeans.plugins.android.preview.PreviewService;
import java.awt.BorderLayout;
import java.awt.EventQueue;
import java.beans.PropertyChangeListener;
import java.io.File;
import javax.swing.ButtonGroup;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JSplitPane;
import javax.swing.JToggleButton;
import javax.swing.JToolBar;
import org.netbeans.core.spi.multiview.MultiViewElement;
import org.netbeans.core.spi.multiview.text.MultiViewEditorElement;
import org.openide.cookies.EditorCookie;
import org.openide.filesystems.FileObject;
import org.openide.filesystems.FileUtil;
import org.openide.util.Lookup;
import org.openide.util.NbBundle.Messages;
import org.openide.util.NbPreferences;
import org.openide.windows.TopComponent;

/**
 * The editor of a layout: text, design, or both beside each other. In code and not a form because it only puts the text editor
 * of NetBeans, known at run time, beside the design.
 */
@Messages({"LBL_LayoutEditor=Layout", "LBL_SOURCE=Source", "LBL_SPLIT=Split", "LBL_DESIGN=Design"})
@MultiViewElement.Registration(displayName = "#LBL_LayoutEditor", mimeType = LayoutDataObject.EDITOR_TYPE, position = 100,
        persistenceType = TopComponent.PERSISTENCE_ONLY_OPENED, preferredID = "AndroidLayout",
        iconBase = "io/github/chris2011/netbeans/plugins/android/layout/layout.svg")
public final class LayoutEditorElement extends MultiViewEditorElement {

    private static final long serialVersionUID = 1L;
    private static final String VIEW = "layoutView";

    private enum View {
        SOURCE, SPLIT, DESIGN;

        private String label() {
            return switch (this) {
                case SOURCE -> Bundle.LBL_SOURCE();
                case SPLIT -> Bundle.LBL_SPLIT();
                case DESIGN -> Bundle.LBL_DESIGN();
            };
        }
    }

    // created when needed: after a restart NetBeans reads this element without calling the constructor
    private transient JPanel content;
    private transient JPanel toolbar;
    private transient JComponent editorToolbar;
    private transient DesignPanel designPanel;
    private transient LayoutDesign design;
    private transient PropertyChangeListener panes;

    public LayoutEditorElement(Lookup lookup) {
        super(lookup);
    }

    @Override
    public JComponent getVisualRepresentation() {
        if (content == null) {
            content = new JPanel(new BorderLayout());
            designPanel = new DesignPanel();
            show(View.valueOf(NbPreferences.forModule(LayoutEditorElement.class).get(VIEW, View.SPLIT.name())));
        }
        return content;
    }

    private void show(View view) {
        JComponent source = super.getVisualRepresentation();
        content.removeAll();
        if (view == View.SPLIT) {
            JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, source, designPanel);
            split.setResizeWeight(0.5);
            split.setDividerLocation(content.getWidth() > 0 ? content.getWidth() / 2 : -1);
            content.add(split);
        } else {
            content.add(view == View.SOURCE ? source : designPanel);
        }
        content.revalidate();
        content.repaint();
        if (design != null && view != View.SOURCE) {
            design.redraw();
        }
    }

    @Override
    public JComponent getToolbarRepresentation() {
        if (toolbar == null) {
            JToolBar views = new JToolBar();
            views.setFloatable(false);
            ButtonGroup group = new ButtonGroup();
            String current = NbPreferences.forModule(LayoutEditorElement.class).get(VIEW, View.SPLIT.name());
            for (View view : View.values()) {
                JToggleButton button = new JToggleButton(view.label(), view.name().equals(current));
                button.addActionListener(event -> {
                    NbPreferences.forModule(LayoutEditorElement.class).put(VIEW, view.name());
                    show(view);
                });
                group.add(button);
                views.add(button);
            }
            toolbar = new JPanel(new BorderLayout());
            toolbar.setOpaque(false);
            toolbar.add(views, BorderLayout.WEST);
        }
        if (editorToolbar == null) { // there is none before the text is loaded
            editorToolbar = super.getToolbarRepresentation();
            if (editorToolbar != null) {
                toolbar.add(editorToolbar);
                toolbar.revalidate();
            }
        }
        return toolbar;
    }

    @Override
    public void componentOpened() {
        super.componentOpened();
        PreviewService.getInstance().editorOpened();
        panes = event -> EventQueue.invokeLater(this::connect); // comes from the thread that loads the text
        EditorCookie.Observable cookie = getLookup().lookup(EditorCookie.Observable.class);
        if (cookie != null) {
            cookie.addPropertyChangeListener(panes);
        }
    }

    @Override
    public void componentShowing() {
        super.componentShowing();
        connect();
        if (design != null) {
            design.redraw(); // colors and texts of the app may be others now
        }
    }

    @Override
    public void componentClosed() {
        super.componentClosed();
        PreviewService.getInstance().editorClosed();
        EditorCookie.Observable cookie = getLookup().lookup(EditorCookie.Observable.class);
        if (cookie != null) {
            cookie.removePropertyChangeListener(panes);
        }
        if (design != null) {
            design.close();
            design = null;
            content = null; // opened again it gets a new panel
        }
    }

    /** The text is loaded in the background, so its editor may come later than this window. */
    private void connect() {
        FileObject fileObject = getLookup().lookup(FileObject.class);
        File file = fileObject == null ? null : FileUtil.toFile(fileObject);
        if (design != null || content == null || file == null || getEditorPane() == null) {
            return;
        }
        design = new LayoutDesign(file, designPanel, getEditorPane());
        designPanel.setListener(design);
        getToolbarRepresentation();
        design.redraw();
    }
}
