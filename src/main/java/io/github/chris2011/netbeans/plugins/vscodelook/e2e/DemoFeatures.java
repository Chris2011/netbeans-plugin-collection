package io.github.chris2011.netbeans.plugins.vscodelook.e2e;

import io.github.chris2011.netbeans.plugins.vscodelook.explorer.Reveal;
import io.github.chris2011.netbeans.plugins.vscodelook.language.LanguagePicker;
import io.github.chris2011.netbeans.plugins.vscodelook.navigator.NavigatorView;
import io.github.chris2011.netbeans.plugins.vscodelook.project.ProjectScope;
import io.github.chris2011.netbeans.plugins.vscodelook.sidebar.SideBar;
import io.github.chris2011.netbeans.plugins.vscodelook.sidebar.sections.SectionLayout;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.io.File;
import java.nio.file.Files;
import java.util.Arrays;
import javax.swing.JComponent;
import javax.swing.JPopupMenu;
import javax.swing.JTextField;
import javax.swing.JTree;
import javax.swing.JViewport;
import javax.swing.SwingUtilities;
import javax.swing.text.JTextComponent;
import org.netbeans.api.editor.completion.Completion;
import org.openide.filesystems.FileUtil;
import org.openide.loaders.DataObject;
import org.openide.nodes.Node;

/** More GIFs of {@link DemoScenario}: views, terminal, editor, title bar, and the Quick Editor. */
final class DemoFeatures extends E2ESupport {

    private static final String FUZZY = DemoScenario.CODE + "palette/Fuzzy.java";
    private static final File PROJECT = new File(System.getProperty(DemoScenario.PROP + ".project"));

    private final DemoScenario demo;

    DemoFeatures(DemoScenario demo) {
        this.demo = demo;
    }

    private interface Step {
        void run() throws Exception;
    }

    private static void edt(Step step) throws Exception {
        onEdt(() -> {
            step.run();
            return null;
        });
    }

    /** What the step does, and its picture. */
    private void frame(Step step, int settleMs, int holdMs) throws Exception {
        edt(step);
        Thread.sleep(settleMs);
        demo.frame(holdMs);
    }

    void stickyScroll() throws Exception {
        JTextComponent editor = DemoScenario.open(FUZZY);
        edt(() -> SideBar.show("explorer", false));
        Reveal.file(Reveal.PROJECTS, DemoScenario.demoFile(FUZZY));
        Thread.sleep(3000);
        JTree tree = onEdt(() -> find(ViewModeSteps.main(), JTree.class));
        scroll(tree, 0, 0);
        scroll(editor, 0, 0);
        demo.frame(1500);
        for (int line = 8; line <= 40; line += 8) {
            scroll(editor, line, line == 40 ? 2600 : 600);
        }
        for (int row = 4; row <= 12; row += 4) {
            scroll(tree, row, row == 12 ? 3000 : 600);
        }
        demo.gif("sticky-scroll.gif");
    }

    /** {@code row} at the top; a picture if it has a time. */
    private void scroll(JComponent in, int row, int holdMs) throws Exception {
        edt(() -> {
            int height = in instanceof JTree ? ((JTree) in).getRowBounds(0).height : ((JTextComponent) in).modelToView2D(0).getBounds().height;
            JViewport port = (JViewport) SwingUtilities.getAncestorOfClass(JViewport.class, in);
            port.setViewPosition(new Point(0, Math.min(row * height, Math.max(0, in.getHeight() - port.getHeight()))));
        });
        Thread.sleep(500);
        if (holdMs > 0) {
            demo.frame(holdMs);
        }
    }

    void outline() throws Exception {
        DemoScenario.open(DemoScenario.CODE + "navigator/NavigatorView.java");
        demo.onlyEditors(0);
        demo.frame(1500);
        for (int y : new int[] {250, 320, 390, 460}) {
            frame(() -> ViewModeSteps.outlineNow().probe(y), 500, 1500);
        }
        frame(() -> {
            JComponent outline = ViewModeSteps.outlineNow();
            for (int id : new int[] {MouseEvent.MOUSE_PRESSED, MouseEvent.MOUSE_RELEASED}) {
                outline.dispatchEvent(new MouseEvent(outline, id, System.currentTimeMillis(), 0, 20, 460, 1, false, MouseEvent.BUTTON1));
            }
            ViewModeSteps.outlineNow().probeEnd();
        }, 1000, 2400);
        demo.gif("editor-outline.gif");
    }

    /** A text file that is HTML: its colors and its completion at once. */
    void languageMode() throws Exception {
        Files.writeString(new File(PROJECT, "mail.txt").toPath(), """
                <html>
                  <body class="mail">
                    <h1>Your order is on its way</h1>
                    <!-- a row for each item -->
                    <table id="items">
                      <tr><td>Keyboard</td><td align="right">1</td></tr>
                      <tr><td>Mouse</td><td align="right">2</td></tr>
                    </table>

                  </body>
                </html>
                """);
        FileUtil.refreshFor(PROJECT);
        JTextComponent editor = DemoScenario.open("mail.txt");
        demo.frame(1800);
        LanguagePicker.Button button = onEdt(() -> find(((javax.swing.JFrame) ViewModeSteps.main()).getRootPane(), LanguagePicker.Button.class));
        JPopupMenu popup = onEdt(() -> LanguagePicker.open(editor, button));
        JTextField filter = (JTextField) ToastSteps.named(popup, "language.filter");
        Thread.sleep(2000); // the icons come one by one
        demo.frame(1800);
        for (String typed : new String[] {"h", "ht", "html"}) {
            frame(() -> filter.setText(typed), 400, typed.length() == 4 ? 1600 : 300);
        }
        frame(() -> filter.dispatchEvent(new KeyEvent(filter, KeyEvent.KEY_PRESSED, System.currentTimeMillis(), 0, KeyEvent.VK_ENTER, '\n')), 2000, 2400);
        frame(() -> {
            int at = editor.getDocument().getText(0, editor.getDocument().getLength()).indexOf("</table>") + 9;
            editor.getDocument().insertString(at, "    <t", null);
            editor.setCaretPosition(at + 6);
            Completion.get().showCompletion();
        }, 3000, 3000);
        demo.gif("language-mode.gif");
        edt(() -> Completion.get().hideAll());
        DataObject.find(DemoScenario.demoFile("mail.txt")).getLookup().lookup(org.openide.cookies.SaveCookie.class).save();
        edt(() -> DataObject.find(DemoScenario.demoFile("mail.txt")).getLookup().lookup(org.openide.cookies.CloseCookie.class).close());
        DemoScenario.demoFile("mail.txt").delete();
    }

    void navigator() throws Exception {
        DemoScenario.open(FUZZY);
        edt(() -> SideBar.show("navigator", false));
        NavigatorView view = onEdt(() -> (NavigatorView) SectionLayout.open(ProjectScope.MAIN, "navigator.symbols"));
        waitForValue(() -> onEdt(() -> view.probe("")), t -> t.contains("isBoundary"));
        Thread.sleep(1000);
        demo.frame(2000);
        for (String typed : new String[] {"i", "ib", "ibo"}) {
            frame(() -> view.probe(typed), 700, typed.length() == 3 ? 2400 : 400);
        }
        frame(() -> view.press(KeyEvent.VK_ENTER), 1000, 2200);
        edt(() -> view.probe(""));
        DemoScenario.open(DemoScenario.CODE + "sidebar/SideBar.java"); // it follows the editor
        waitForValue(() -> onEdt(() -> view.probe("")), t -> t.contains("searchFor"));
        Thread.sleep(1000);
        demo.frame(2600);
        demo.gif("navigator.gif");
        edt(() -> SideBar.show("explorer", false));
    }

    /** A file opens in the Explorer, a click on a method goes there; files that belong together. */
    void fileStructure() throws Exception {
        File web = new File(PROJECT, "web");
        web.mkdirs();
        for (String name : new String[] {"package.json", "package-lock.json", "shop.scss", "shop.css", "shop.css.map"}) {
            Files.writeString(new File(web, name).toPath(), name.endsWith("ss") ? ".shop {\n    color: teal;\n}\n" : "{\n    \"name\": \"shop\",\n    \"version\": \"1.0.0\"\n}\n");
        }
        FileUtil.refreshFor(PROJECT);
        JTextComponent editor = DemoScenario.open(FUZZY);
        edt(() -> SideBar.show("explorer", false));
        edt(() -> editor.setCaretPosition(0));
        scroll(editor, 0, 0);
        Reveal.file(Reveal.PROJECTS, DemoScenario.demoFile(FUZZY));
        Thread.sleep(3000);
        demo.frame(1800);
        Node file = StructureSteps.open(Reveal.PROJECTS, DemoScenario.demoFile(FUZZY));
        JTree tree = onEdt(() -> find(ViewModeSteps.main(), JTree.class));
        Node[] type = {null};
        if (!waitFor(() -> (type[0] = child(file, "Fuzzy")) != null)) {
            throw new AssertionError("in the file: " + Arrays.toString(file.getChildren().getNodes()));
        }
        frame(() -> {
            int row = tree.getLeadSelectionRow();
            for (int i = 1; i <= file.getChildren().getNodesCount(); i++) {
                tree.expandRow(row + i);
            }
            Rectangle last = tree.getRowBounds(Math.min(tree.getRowCount() - 1, row + 7));
            tree.scrollRectToVisible(new Rectangle(0, last.y, 1, last.height)); // the icons, too
        }, 1200, 2200);
        Node method = onEdt(() -> child(type[0], "isBoundary"));
        frame(() -> method.getPreferredAction().actionPerformed(new ActionEvent(method, ActionEvent.ACTION_PERFORMED, "")), 1200, 2200);
        StructureSteps.open(Reveal.FILES, DemoScenario.demoFile("web/shop.css.map"));
        StructureSteps.open(Reveal.FILES, DemoScenario.demoFile("web/package-lock.json"));
        Thread.sleep(1000);
        demo.frame(3000);
        demo.gif("file-structure.gif");
        DemoScenario.demoFile("web").delete();
    }

    private static Node child(Node of, String name) {
        return Arrays.stream(of.getChildren().getNodes()).filter(n -> n.getShortDescription().startsWith(name)).findFirst().orElse(null);
    }
}
