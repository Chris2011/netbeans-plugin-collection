package io.github.chris2011.netbeans.plugins.vscodelook.navigator;

import static org.junit.Assert.assertEquals;
import static org.junit.Assume.assumeFalse;
import static org.junit.Assume.assumeNotNull;

import io.github.chris2011.netbeans.plugins.vscodelook.structure.StructureNodes;
import java.awt.GraphicsEnvironment;
import java.awt.event.KeyEvent;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.function.Consumer;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import org.junit.Test;
import org.openide.filesystems.FileObject;
import org.openide.filesystems.FileUtil;
import org.openide.loaders.DataObject;

/** The Navigator without NetBeans' panels. */
public class NavigatorViewTest {

    /** Was a NullPointerException: an empty List.of() cannot be asked for null. */
    @Test
    public void noFileIsOpen() throws Exception {
        SwingUtilities.invokeAndWait(() -> assertEquals("none", new NavigatorView((DataObject) null, () -> { }).state()));
    }

    /** As in the command palette: a row is always selected, the arrow keys move from there, a text selects the best one. */
    @Test
    public void aRowIsSelected() throws Exception {
        assumeFalse(GraphicsEnvironment.isHeadless());
        FileObject file = FileUtil.createMemoryFileSystem().getRoot().createData("Box.java");
        try (OutputStream out = file.getOutputStream()) {
            out.write("class Box {\n    int size;\n    class Lid {\n        void openLid() {\n        }\n    }\n}\n".getBytes(StandardCharsets.UTF_8));
        }
        assumeNotNull(StructureNodes.symbols(file)); // no grammars for this machine
        DataObject data = DataObject.find(file);
        JFrame[] window = new JFrame[1];
        NavigatorView[] view = new NavigatorView[1];
        SwingUtilities.invokeAndWait(() -> {
            view[0] = new NavigatorView(data, () -> { });
            window[0] = new JFrame();
            window[0].add(view[0]);
            window[0].setSize(400, 400);
            window[0].setVisible(true);
        });
        try {
            is(view[0], null, "0 of 3 Box");
            is(view[0], v -> v.press(KeyEvent.VK_DOWN), "1 of 3 size");
            is(view[0], v -> v.probe("ol"), "2 of 3 openLid"); // in a class in the class
            is(view[0], v -> v.press(KeyEvent.VK_UP), "1 of 3 Lid");
            is(view[0], v -> v.probe(""), "0 of 3 Box");
        } finally {
            SwingUtilities.invokeAndWait(window[0]::dispose);
        }
    }

    private static void is(NavigatorView view, Consumer<NavigatorView> step, String selected) throws Exception {
        String[] now = new String[1];
        if (step != null) {
            SwingUtilities.invokeAndWait(() -> step.accept(view));
        }
        for (int i = 0; i < 100 && !selected.equals(now[0]); i++) { // the file is read in the background
            Thread.sleep(i == 0 ? 0 : 50);
            SwingUtilities.invokeAndWait(() -> now[0] = view.selected());
        }
        assertEquals(selected, now[0]);
    }
}
