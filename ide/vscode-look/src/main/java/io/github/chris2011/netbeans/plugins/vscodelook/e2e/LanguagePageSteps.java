package io.github.chris2011.netbeans.plugins.vscodelook.e2e;

import io.github.chris2011.netbeans.plugins.vscodelook.options.AllOptions;
import io.github.chris2011.netbeans.plugins.vscodelook.options.OptionsWindow;
import java.awt.Dialog;
import java.io.File;
import java.nio.file.Files;
import javax.swing.JButton;
import javax.swing.JList;
import org.json.simple.JSONArray;
import org.json.simple.JSONObject;
import org.json.simple.JSONValue;
import org.openide.cookies.OpenCookie;
import org.openide.filesystems.FileObject;
import org.openide.filesystems.FileUtil;
import org.openide.loaders.DataObject;
import org.openide.util.NbPreferences;
import org.openide.windows.TopComponent;
import org.openide.windows.WindowManager;

/** A TextMate language removed in the options (Editor, Language Servers) while a file of it is open. */
final class LanguagePageSteps extends E2ESupport {

    Boolean openEditorSurvivesRemoval() throws Exception {
        JSONArray all = (JSONArray) JSONValue.parse(NbPreferences.root().node("org/netbeans/modules/lsp/client")
                .get("language.descriptions", "[]"));
        if (all.isEmpty()) {
            throw new AssertionError("no TextMate language in this user directory");
        }
        JSONObject language = (JSONObject) all.get(0);
        String registration = "Editors/" + language.get("mimeType") + "/MultiView/source.instance";
        File file = File.createTempFile("language", "." + language.get("extensions").toString().split(" ")[0]);
        Files.writeString(file.toPath(), "text\n");
        FileObject fo = FileUtil.toFileObject(FileUtil.normalizeFile(file));
        onEdt(() -> {
            DataObject.find(fo).getLookup().lookup(OpenCookie.class).open();
            return null;
        });
        if (!waitFor(() -> editor(fo) != null) || !fo.getMIMEType().equals(language.get("mimeType"))) {
            throw new AssertionError("no editor of " + fo + " (" + fo.getMIMEType() + ")");
        }
        try {
            if (!waitFor(() -> AllOptions.find(AllOptions.load(FileUtil.getConfigRoot()), AllOptions.LANGUAGE_SERVERS) != null)) {
                StringBuilder pages = new StringBuilder();
                AllOptions.load(FileUtil.getConfigRoot()).forEach(c -> c.pages.forEach(p -> pages.append(p.path).append(' ')));
                throw new AssertionError("the options have no page Language Servers, only " + pages);
            }
            OptionsWindow w = onEdt(OptionsWindow::new);
            Dialog dialog = onEdt(() -> {
                Dialog d = w.createDialog(false);
                d.setVisible(true);
                w.select(AllOptions.LANGUAGE_SERVERS);
                return d;
            });
            boolean removed = waitFor(() -> removeFirst(dialog)); // the page may load in the background
            onEdt(() -> {
                w.applyAll();
                dialog.dispose();
                return null;
            });
            if (!removed) {
                throw new AssertionError("no list of languages on " + w.shownPath());
            }
            onEdt(() -> null); // the page saves later on the event thread
            Thread.sleep(2000);
            if (FileUtil.getConfigFile(registration) != null) {
                throw new AssertionError("still there: " + registration);
            }
            onEdt(() -> {
                for (TopComponent tc : TopComponent.getRegistry().getOpened()) {
                    WindowManager.getDefault().findTopComponentID(tc); // NullPointerException
                }
                return null;
            });
            if (editor(fo) == null) {
                throw new AssertionError("the file is not open any more");
            }
        } finally {
            onEdt(() -> {
                TopComponent tc = editor(fo);
                return tc == null || tc.close();
            });
            fo.delete();
        }
        return true;
    }

    /** Chooses the first language of the page and presses Remove; false: not there yet. */
    private static boolean removeFirst(Dialog dialog) {
        java.util.ArrayDeque<java.awt.Component> todo = new java.util.ArrayDeque<>(java.util.List.of(dialog));
        JList<?> list = null;
        JButton remove = null;
        while (!todo.isEmpty()) {
            java.awt.Component c = todo.poll();
            if (c instanceof JList<?> l && l.getModel().getSize() > 0
                    && l.getModel().getElementAt(0).getClass().getName().contains("LanguageDescription")) {
                list = l;
            } else if (c instanceof JButton b && "Remove".equals(b.getText())) {
                remove = b;
            }
            if (c instanceof java.awt.Container box) {
                todo.addAll(java.util.Arrays.asList(box.getComponents()));
            }
        }
        if (list == null || remove == null) {
            return false;
        }
        list.setSelectedIndex(0);
        remove.doClick();
        return true;
    }

    private static TopComponent editor(FileObject fo) {
        for (TopComponent tc : TopComponent.getRegistry().getOpened()) {
            DataObject d = tc.getLookup().lookup(DataObject.class);
            if (d != null && fo.equals(d.getPrimaryFile()) && WindowManager.getDefault().isEditorTopComponent(tc)) {
                return tc;
            }
        }
        return null;
    }
}
