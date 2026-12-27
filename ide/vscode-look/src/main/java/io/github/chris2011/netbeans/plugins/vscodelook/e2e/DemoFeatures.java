package io.github.chris2011.netbeans.plugins.vscodelook.e2e;

import com.jediterm.terminal.ui.JediTermWidget;
import io.github.chris2011.netbeans.plugins.vscodelook.explorer.Reveal;
import io.github.chris2011.netbeans.plugins.vscodelook.language.LanguagePicker;
import io.github.chris2011.netbeans.plugins.vscodelook.menu.BurgerMenu;
import io.github.chris2011.netbeans.plugins.vscodelook.navigator.NavigatorView;
import io.github.chris2011.netbeans.plugins.vscodelook.panel.Toasts;
import io.github.chris2011.netbeans.plugins.vscodelook.plugins.PluginsView;
import io.github.chris2011.netbeans.plugins.vscodelook.project.ProjectScope;
import io.github.chris2011.netbeans.plugins.vscodelook.scm.GitChanges;
import io.github.chris2011.netbeans.plugins.vscodelook.scm.GraphView;
import io.github.chris2011.netbeans.plugins.vscodelook.scm.ScmOpen;
import io.github.chris2011.netbeans.plugins.vscodelook.scm.ScmView;
import io.github.chris2011.netbeans.plugins.vscodelook.settings.Settings;
import io.github.chris2011.netbeans.plugins.vscodelook.sidebar.SideBar;
import io.github.chris2011.netbeans.plugins.vscodelook.sidebar.sections.SectionLayout;
import io.github.chris2011.netbeans.plugins.vscodelook.terminal.TerminalCard;
import io.github.chris2011.netbeans.plugins.vscodelook.terminal.TerminalPanel;
import io.github.chris2011.netbeans.plugins.vscodelook.terminal.TerminalProfiles;
import io.github.chris2011.netbeans.plugins.vscodelook.terminal.TerminalSession;
import io.github.chris2011.netbeans.plugins.vscodelook.theme.Zoom;
import io.github.chris2011.netbeans.plugins.vscodelook.viewmode.MainWindowView;
import io.github.chris2011.netbeans.plugins.vscodelook.viewmode.ViewMode;
import io.github.chris2011.netbeans.plugins.vscodelook.viewmode.ViewModes;
import io.github.chris2011.netbeans.plugins.vscodelook.viewmode.ViewWindow;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeUnit;
import javax.swing.AbstractButton;
import javax.swing.JComponent;
import javax.swing.JPopupMenu;
import javax.swing.JTextField;
import javax.swing.JTree;
import javax.swing.JViewport;
import javax.swing.MenuSelectionManager;
import javax.swing.SwingUtilities;
import javax.swing.text.JTextComponent;
import org.netbeans.api.editor.completion.Completion;
import org.openide.awt.Notification;
import org.openide.awt.NotificationDisplayer;
import org.openide.awt.NotificationDisplayer.Category;
import org.openide.awt.NotificationDisplayer.Priority;
import org.openide.filesystems.FileObject;
import org.openide.filesystems.FileUtil;
import org.openide.loaders.DataObject;
import org.openide.modules.Places;
import org.openide.nodes.Node;
import org.openide.windows.TopComponent;
import org.openide.windows.WindowManager;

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

    /** Output with a link, the file it opens, a second terminal beside it, the card. */
    void terminal() throws Exception {
        DemoScenario.open(FUZZY);
        TerminalPanel panel = onEdt(TerminalPanel::get);
        edt(() -> {
            panel.open();
            panel.killAll();
            panel.newTerminal(TerminalProfiles.preferred(), PROJECT);
        });
        waitFor(() -> panel.sessions().size() == 1 && panel.sessions().get(0).screenText().contains(PROJECT.getName()));
        TerminalSession first = onEdt(() -> panel.sessions().get(0));
        String enter = TerminalProfiles.isWindows() ? "\r" : "\n";
        first.send("git log --oneline -4" + enter);
        waitFor(() -> first.screenText().contains("Initial import"));
        Thread.sleep(500);
        demo.frame(1800);
        first.send("echo scripts/release.go:12: undefined: version" + enter);
        waitFor(() -> first.screenText().lines().anyMatch(l -> l.startsWith("scripts/release.go:12")));
        Thread.sleep(500);
        com.jediterm.terminal.ui.TerminalPanel cells = ((JediTermWidget) first.component).getTerminalPanel();
        Point link = onEdt(() -> TerminalLinkSteps.find(cells, "release.go:12"));
        frame(() -> cells.dispatchEvent(TerminalLinkSteps.event(cells, MouseEvent.MOUSE_MOVED, link, InputEvent.CTRL_DOWN_MASK, 0)), 300, 2200);
        edt(() -> {
            for (int id : new int[] {MouseEvent.MOUSE_PRESSED, MouseEvent.MOUSE_RELEASED}) {
                cells.dispatchEvent(TerminalLinkSteps.event(cells, id, link, InputEvent.CTRL_DOWN_MASK, MouseEvent.BUTTON1));
            }
        });
        Thread.sleep(3000);
        demo.frame(2200);
        edt(panel::split);
        waitFor(() -> panel.sessions().size() == 2 && panel.sessions().get(1).screenText().contains(PROJECT.getName()));
        TerminalSession second = onEdt(() -> panel.sessions().get(1));
        second.send("git branch" + enter);
        waitFor(() -> second.screenText().contains("* main"));
        Thread.sleep(500);
        demo.frame(2000);
        demo.gif.add(onEdt(() -> { // it goes at once while the mouse is elsewhere
            TerminalCard.show(panel, second, new Rectangle(panel.getWidth() / 2 + 20, 4, 120, 20));
            return demo.captureNow();
        }), 4000);
        demo.gif("terminal.gif");
        edt(() -> {
            TerminalCard.hide();
            panel.killAll();
            panel.close();
        });
    }

    /** The changes of a file, the files of a commit. */
    void sourceControl() throws Exception {
        DemoScenario.open(FUZZY);
        edt(() -> SideBar.show("scm", false));
        GraphView graph = onEdt(() -> ScmView.instance().graph);
        waitForValue(() -> onEdt(graph::report), r -> r.contains("Initial import"));
        Thread.sleep(2500);
        demo.frame(2000);
        GitChanges.Entry changed = GitChanges.read(PROJECT).changes.stream().filter(e -> e.path.endsWith("Palette.java")).findFirst().orElseThrow();
        frame(() -> ScmOpen.diff(PROJECT, changed), 4000, 3000);
        edt(() -> graph.openRow(1));
        waitForValue(() -> onEdt(graph::report), r -> r.contains("file "));
        Thread.sleep(1000);
        demo.frame(2800);
        demo.gif("source-control.gif");
        edt(() -> {
            for (TopComponent tc : new ArrayList<>(TopComponent.getRegistry().getOpened())) {
                if (String.valueOf(tc.getDisplayName()).endsWith("(Working Tree)")) {
                    tc.close();
                }
            }
            SideBar.show("explorer", false);
        });
    }

    void toasts() throws Exception {
        DemoScenario.open(FUZZY);
        demo.frame(1000);
        NotificationDisplayer all = NotificationDisplayer.getDefault();
        javax.swing.Icon none = new javax.swing.ImageIcon(new java.awt.image.BufferedImage(16, 16, java.awt.image.BufferedImage.TYPE_INT_ARGB));
        List<Notification> notes = new ArrayList<>();
        notes.add(all.notify("Tests passed", none, "vscode-look: 412 tests in 38 s", null, Priority.NORMAL));
        Thread.sleep(1200);
        demo.frame(1300);
        notes.add(all.notify("Dependency updates", none, "Three libraries have a newer version.", e -> {
        }, Priority.NORMAL, Category.WARNING));
        Thread.sleep(1200);
        demo.frame(1300);
        notes.add(all.notify("Build failed", none, "release.go:12: undefined: version. ".repeat(8), null, Priority.HIGH, Category.ERROR));
        Thread.sleep(1200);
        demo.frame(2600);
        frame(() -> ((AbstractButton) ToastSteps.named(Toasts.components().get(0), "toast.close")).doClick(), 800, 1300);
        frame(() -> ((AbstractButton) ToastSteps.named(Toasts.components().get(1), "toast.showDetails")).doClick(), 1500, 3000);
        demo.gif("notifications.gif");
        edt(() -> {
            notes.forEach(Notification::clear);
            TopComponent center = WindowManager.getDefault().findTopComponent("NotificationCenterTopComponent");
            if (center != null) {
                center.close();
            }
        });
    }

    /** One button, as many as fit, all of them. */
    void menus() throws Exception {
        DemoScenario.open(FUZZY);
        demo.part = new Rectangle(0, 0, ViewModeSteps.main().getWidth(), 460);
        demo.frame(1200);
        try {
            openMenus();
            Settings.prefs().put(Settings.MENU, Settings.MENU_OVERFLOW);
            Thread.sleep(1500);
            demo.frame(1600);
            openMenus();
            Settings.prefs().put(Settings.MENU, Settings.MENU_FULL);
            Thread.sleep(1500);
            demo.frame(2400);
            demo.gif("menus.gif");
        } finally {
            Settings.prefs().remove(Settings.MENU);
        }
    }

    private void openMenus() throws Exception {
        frame(() -> ((BurgerMenu) Arrays.stream(BurgerMenu.Mode.mainMenuBar().getComponents()).filter(BurgerMenu.class::isInstance)
                .findFirst().orElseThrow()).doClick(), 800, 2000);
        edt(() -> MenuSelectionManager.defaultManager().clearSelectedPath());
        Thread.sleep(300);
    }

    /** Parts of the window hidden and back, only the text, the whole IDE larger. */
    void viewModes() throws Exception {
        DemoScenario.open(FUZZY);
        TopComponent output = onEdt(() -> WindowManager.getDefault().findTopComponent("output"));
        frame(() -> {
            output.open();
            output.requestVisible();
        }, 1500, 1600);
        frame(() -> MainWindowView.INSTANCE.toggle(ViewWindow.Area.LEFT), 1500, 1500);
        frame(() -> MainWindowView.INSTANCE.toggle(ViewWindow.Area.BOTTOM), 1500, 1500);
        edt(() -> MainWindowView.INSTANCE.toggle(ViewWindow.Area.LEFT));
        Thread.sleep(1500);
        frame(() -> ViewModes.set(MainWindowView.INSTANCE, ViewMode.DISTRACTION_FREE), 2000, 2600);
        frame(() -> ViewModes.set(MainWindowView.INSTANCE, null), 2000, 1200);
        try {
            for (int i = 0; i < 3; i++) {
                frame(() -> Zoom.step(1), 2000, 1300);
            }
        } finally {
            frame(() -> Zoom.step(0), 2000, 1500);
        }
        demo.gif("view-modes.gif");
        edt(output::close);
    }

    /** The plugin with the most downloads, and an installed one. */
    void pluginPage() throws Exception {
        Settings.prefs().put("plugins.sort", "downloads");
        SideBar.show("plugins", false);
        PluginsView view = onEdt(PluginsView::instance);
        try {
            edt(() -> view.reload(true));
            if (!waitFor(() -> PluginPageSteps.rows(view.availablePanel) > 5)) {
                throw new AssertionError("no catalog");
            }
            Thread.sleep(8000); // the downloads come page by page
            demo.frame(2000);
            frame(() -> PluginPageSteps.open(view, view.availablePanel, null), 3000, 2800);
            frame(() -> PluginPageSteps.open(view, view.installedPanel, ViewSteps.SELF), 2000, 2800);
            demo.gif("plugin-page.gif");
        } finally {
            Settings.prefs().remove("plugins.sort");
            edt(() -> {
                if (view.page != null) {
                    view.page.close();
                }
                SideBar.show("explorer", false);
            });
        }
    }

    /** Its own program makes the pictures. */
    void quickEditor() throws Exception {
        Path script = Files.writeString(new File(PROJECT, "scripts/install.ps1").toPath(), """
                # Installs the plugin into the user directory of NetBeans.
                param(
                    [string] $Version = "31",
                    [switch] $Restart
                )

                $target = Join-Path $env:APPDATA "NetBeans\\$Version\\modules"

                function Install-Module([string] $File) {
                    if (-not (Test-Path $File)) {
                        throw "No file $File"
                    }
                    Copy-Item $File -Destination $target -Force
                }

                Get-ChildItem build -Filter *.jar | ForEach-Object {
                    Write-Host "Install $($_.Name) for version $Version"
                    Install-Module $_.FullName
                }
                """);
        Path out = Places.getUserDirectory().toPath().resolveSibling("quick-demo");
        List<String> command = QuickEditorSteps.byItself(out, ".QuickEditorDemo\"");
        FileObject code = DemoScenario.demoFile(FUZZY);
        Process p = new ProcessBuilder(command.get(0), command.get(1), new File(System.getProperty(DemoScenario.PROP), "quick-editor.gif").getPath(),
                FileUtil.toFile(code).getPath(), new File(PROJECT, "scripts/release.go").getPath(), script.toString())
                .redirectErrorStream(true).redirectOutput(out.resolve("program.log").toFile()).start();
        if (!p.waitFor(90, TimeUnit.SECONDS) || p.exitValue() != 0) {
            p.destroy();
            throw new AssertionError(Files.readString(out.resolve("program.log")));
        }
        Files.delete(script);
    }
}
