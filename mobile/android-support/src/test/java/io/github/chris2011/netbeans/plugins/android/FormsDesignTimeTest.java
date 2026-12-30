package io.github.chris2011.netbeans.plugins.android;

import io.github.chris2011.netbeans.plugins.android.layout.DesignPanel;
import javax.swing.SwingUtilities;
import org.junit.Test;

import static org.junit.Assert.assertTrue;

/** The panel opens without an open layout, as the GUI Builder does it. */
public class FormsDesignTimeTest {

    @Test
    public void designPanelOpens() throws Exception {
        SwingUtilities.invokeAndWait(() -> assertTrue(new DesignPanel().getComponentCount() > 0));
    }
}
