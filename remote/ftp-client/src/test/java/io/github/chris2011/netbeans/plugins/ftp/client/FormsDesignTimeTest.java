package io.github.chris2011.netbeans.plugins.ftp.client;

import static org.junit.Assert.assertNotNull;

import java.awt.Component;
import java.awt.Dimension;
import java.awt.image.BufferedImage;
import java.lang.reflect.Constructor;
import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import org.junit.Test;

/**
 * The Matisse GUI builder creates the panels of the forms with their no-arg constructor and
 * without the explorer window being attached. This must not fail.
 */
public class FormsDesignTimeTest {

    private static final String[] DESIGN_TIME_CLASSES = {
        "io.github.chris2011.netbeans.plugins.ftp.client.explorer.miller.MillerColumnsPanel",
        "io.github.chris2011.netbeans.plugins.ftp.client.explorer.miller.MillerColumnsContainer",
        "io.github.chris2011.netbeans.plugins.ftp.client.explorer.tree.FtpTreePanel",
        "io.github.chris2011.netbeans.plugins.ftp.client.connection.ConnectionPanel",
        "io.github.chris2011.netbeans.plugins.ftp.client.connection.PasswordPanel",
        "io.github.chris2011.netbeans.plugins.ftp.client.archive.ArchiveOptionsPanel",
    };

    @Test
    public void panelsCanBeCreatedWithoutExplorerWindow() throws Exception {
        Exception[] failure = new Exception[1];
        SwingUtilities.invokeAndWait(() -> {
            try {
                for (String name : DESIGN_TIME_CLASSES) {
                    Constructor<?> ctor = Class.forName(name).getDeclaredConstructor();
                    ctor.setAccessible(true);
                    JComponent c = (JComponent) ctor.newInstance();
                    assertNotNull(name, c);
                    // what the designer does next: size, lay out and paint the component
                    c.setSize(new Dimension(800, 500));
                    layoutRecursively(c);
                    BufferedImage img = new BufferedImage(800, 500, BufferedImage.TYPE_INT_ARGB);
                    c.paint(img.getGraphics());
                }
            } catch (Exception e) {
                failure[0] = e;
            }
        });
        if (failure[0] != null) {
            throw failure[0];
        }
    }

    private static void layoutRecursively(Component c) {
        c.doLayout();
        if (c instanceof java.awt.Container container) {
            for (Component child : container.getComponents()) {
                layoutRecursively(child);
            }
        }
    }
}
