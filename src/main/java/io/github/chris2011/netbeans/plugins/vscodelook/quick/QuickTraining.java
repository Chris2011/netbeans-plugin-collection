package io.github.chris2011.netbeans.plugins.vscodelook.quick;

import java.awt.EventQueue;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import org.netbeans.editor.ext.ExtKit;

/**
 * One start of the Quick Editor that nobody sees, beyond the edge of the screen: Java writes the classes it used into an
 * archive when it ends. With it the editor starts in a fraction of the time, from the first time on. Started by the IDE
 * ({@link QuickEditorSetup}); the argument is a file to show.
 */
final class QuickTraining {

    private QuickTraining() {
    }

    public static void main(String[] args) throws Exception {
        Path file = Path.of(args[0]);
        Files.writeString(file, "import java.util.List;\n\n/** A box. */\npublic class Training {\n    int size = 12; // its size\n\n"
                + "    String name(List<String> parts) {\n        return \"box\";\n    }\n}\n");
        QuickPlatform.findFonts();
        QuickTab[] tab = new QuickTab[1];
        QuickEditor.start(file, () -> {
            QuickEditor e = new QuickEditor();
            e.setFocusableWindowState(false); // whoever is typing goes on typing
            e.setType(java.awt.Window.Type.UTILITY); // not in the task bar
            e.setLocation(-32000, -32000);
            try {
                tab[0] = e.add(TextFile.read(file));
            } catch (java.io.IOException ex) {
                throw new java.io.UncheckedIOException(ex);
            }
            e.setVisible(true);
        });
        QuickPlatform.warmUp();
        Thread.sleep(3000); // the colors and the outline come from other threads
        EventQueue.invokeAndWait(() -> {
            java.awt.Component window = tab[0].getTopLevelAncestor();
            window.paint(new BufferedImage(window.getWidth(), window.getHeight(), BufferedImage.TYPE_INT_RGB).getGraphics());
            tab[0].perform(ExtKit.buildPopupMenuAction);
        });
        Files.delete(file);
        System.exit(0);
    }
}
