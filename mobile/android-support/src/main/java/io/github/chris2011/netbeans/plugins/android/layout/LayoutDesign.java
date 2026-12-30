package io.github.chris2011.netbeans.plugins.android.layout;

import io.github.chris2011.netbeans.plugins.android.layout.LayoutXml.Edit;
import io.github.chris2011.netbeans.plugins.android.layout.LayoutXml.Element;
import io.github.chris2011.netbeans.plugins.android.preview.Preview;
import io.github.chris2011.netbeans.plugins.android.preview.Preview.Request;
import io.github.chris2011.netbeans.plugins.android.preview.Preview.Screen;
import io.github.chris2011.netbeans.plugins.android.preview.PreviewService;
import io.github.chris2011.netbeans.plugins.android.preview.ProjectLibraries;
import java.awt.EventQueue;
import java.awt.Toolkit;
import java.io.File;
import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.util.List;
import javax.swing.JEditorPane;
import javax.swing.Timer;
import javax.swing.event.CaretListener;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.BadLocationException;
import javax.swing.text.StyledDocument;
import org.openide.text.NbDocument;
import org.openide.util.Exceptions;
import org.openide.util.NbBundle.Messages;

/** Keeps the text and the design of one layout together: the text is the truth, the design changes it and is drawn from it. */
@Messages({"MSG_Drawing=Drawing...", "# {0} - megabytes", "MSG_NotInstalled=The preview needs the renderer of Android Studio, a download of {0} MB from Google and Maven Central.",
    "MSG_NoLibraries=Without the libraries of the app: drawn with a system theme, other views are gray boxes.", "MSG_LibrariesNeedGradle=This layout belongs to no Gradle project",
    "LBL_Installing=Renderer for Android layouts", "LBL_LoadingLibraries=Libraries of the Android app"})
final class LayoutDesign implements DesignListener, DocumentListener {

    private static final int DELAY_MS = 400;
    private static final String APP_NAMESPACE = "xmlns:app";

    private final File file;
    private final DesignPanel panel;
    private final JEditorPane editor;
    private final StyledDocument document;
    private final Timer delay = new Timer(DELAY_MS, event -> redraw());
    private final CaretListener caret = event -> showSelected();
    private LayoutXml xml;
    private int request;

    LayoutDesign(File file, DesignPanel panel, JEditorPane editor) {
        this.file = file;
        this.panel = panel;
        this.editor = editor;
        document = (StyledDocument) editor.getDocument();
        delay.setRepeats(false);
        document.addDocumentListener(this);
        editor.addCaretListener(caret);
        parse();
    }

    void close() {
        delay.stop();
        request++; // nobody waits for a drawing any more
        document.removeDocumentListener(this);
        editor.removeCaretListener(caret);
    }

    @Override
    public void insertUpdate(DocumentEvent event) {
        changed();
    }

    @Override
    public void removeUpdate(DocumentEvent event) {
        changed();
    }

    @Override
    public void changedUpdate(DocumentEvent event) {
        // colors only
    }

    private void changed() {
        EventQueue.invokeLater(() -> { // the document is locked now
            parse();
            delay.restart();
        });
    }

    private void parse() {
        xml = new LayoutXml(text());
        showSelected();
    }

    private String text() {
        String[] text = {""};
        document.render(() -> {
            try {
                text[0] = document.getText(0, document.getLength());
            } catch (BadLocationException ex) {
                Exceptions.printStackTrace(ex);
            }
        });
        return text[0];
    }

    private Element selected() {
        return xml.at(editor.getCaretPosition());
    }

    private void showSelected() {
        panel.showSelected(selected());
    }

    @Override
    public void redraw() {
        PreviewService service = PreviewService.getInstance();
        String text = text();
        Screen screen = panel.screen();
        int number = ++request;
        panel.showState(List.of(Bundle.MSG_Drawing()));
        service.worker().post(() -> {
            if (!service.isInstalled()) {
                EventQueue.invokeLater(() -> {
                    panel.setInstallVisible(true);
                    panel.showState(List.of(Bundle.MSG_NotInstalled(service.megabytes())));
                });
                return;
            }
            boolean[] wanted = {false};
            try {
                EventQueue.invokeAndWait(() -> wanted[0] = number == request); // while typing only the last one counts
            } catch (InterruptedException | InvocationTargetException ex) {
                return;
            }
            if (wanted[0]) {
                Preview preview = draw(service, text, screen);
                EventQueue.invokeLater(() -> {
                    if (number == request) {
                        panel.setInstallVisible(false);
                        panel.showPreview(preview);
                    }
                });
            }
        });
    }

    private Preview draw(PreviewService service, String text, Screen screen) {
        AndroidModule module = AndroidModule.of(file);
        File libraries = module.folder() == null ? null : ProjectLibraries.listOf(module.folder());
        boolean complete = libraries != null && libraries.isFile();
        boolean ownTheme = module.theme() != null && (complete || module.theme().startsWith("android:"));
        String theme = ownTheme ? module.theme() : screen.night() ? "android:Theme.Material.NoActionBar" : "android:Theme.Material.Light.NoActionBar";
        try {
            Preview preview = service.draw(new Request(text, theme, screen, complete ? libraries.getPath() : "", module.resFolders()));
            return complete || !preview.messages().isEmpty() ? preview : new Preview(preview.image(), preview.views(), List.of(Bundle.MSG_NoLibraries()));
        } catch (IOException ex) {
            return new Preview(null, List.of(), List.of(ex.toString()));
        }
    }

    @Override
    public void select(int number) {
        Element element = xml.element(number);
        if (element != null) {
            editor.setCaretPosition(Math.min(element.start + 1, document.getLength())); // the caret tells the panel
        }
    }

    @Override
    public void insert(PaletteItem item, int target) {
        Element place = target >= 0 ? xml.element(target) : selected();
        if (place == null) {
            place = xml.element(0);
        }
        if (place == null) {
            return; // nothing to put it into
        }
        boolean inside = place.parent == null || PaletteItem.isGroup(place.name);
        boolean constrained = (inside ? place : place.parent).name.endsWith("ConstraintLayout");
        String tag = item.xml(constrained);
        Edit edit = inside ? xml.addInto(place, tag) : xml.addBehind(place, tag);
        Element root = xml.element(0);
        Edit namespace = constrained && root.attribute(APP_NAMESPACE) == null
                ? xml.setAttribute(root, APP_NAMESPACE, "http://schemas.android.com/apk/res-auto") : null;
        apply(edit, namespace);
        int added = edit.offset() + edit.text().indexOf('<') + 1 + (namespace == null ? 0 : namespace.text().length());
        editor.setCaretPosition(added);
    }

    @Override
    public void deleteSelected() {
        Element element = selected();
        if (element != null && element.parent != null) { // a layout needs its first element
            apply(xml.remove(element), null);
        }
    }

    @Override
    public void setAttribute(String name, String value) {
        Element element = selected();
        if (element != null) {
            apply(xml.setAttribute(element, name, value), null);
        }
    }

    /** Both are one step for undo. @param earlier at a lower place in the text, or null */
    private void apply(Edit edit, Edit earlier) {
        try {
            NbDocument.runAtomicAsUser(document, () -> {
                replace(edit);
                if (earlier != null) {
                    replace(earlier);
                }
            });
            xml = new LayoutXml(text());
        } catch (BadLocationException ex) {
            Toolkit.getDefaultToolkit().beep(); // a guarded or read-only file
        }
    }

    private void replace(Edit edit) {
        try {
            if (edit.length() > 0) {
                document.remove(edit.offset(), edit.length());
            }
            if (!edit.text().isEmpty()) {
                document.insertString(edit.offset(), edit.text(), null);
            }
        } catch (BadLocationException ex) {
            throw new IllegalStateException(ex);
        }
    }

    @Override
    public void install() {
        LongWork.run(Bundle.LBL_Installing(), panel, PreviewService.getInstance().megabytes(), PreviewService.getInstance()::install, this::redraw);
    }

    @Override
    public void loadLibraries() {
        LongWork.run(Bundle.LBL_LoadingLibraries(), panel, 0, progress -> {
            File module = AndroidModule.of(file).folder();
            if (module == null) {
                throw new IOException(Bundle.MSG_LibrariesNeedGradle());
            }
            ProjectLibraries.load(module);
        }, this::redraw);
    }
}
