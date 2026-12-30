package io.github.chris2011.netbeans.plugins.nbpio.wizard;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import io.github.chris2011.netbeans.plugins.nbpio.cli.Board;
import io.github.chris2011.netbeans.plugins.nbpio.examples.ArduinoExample;
import io.github.chris2011.netbeans.plugins.nbpio.examples.ArduinoExamples;
import java.awt.Component;
import java.awt.Container;
import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.stream.Stream;
import javax.swing.JComboBox;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class SetupPanelTest {

    private static final Board UNO = new Board("uno", "Arduino Uno", "atmelavr", List.of("arduino"));
    private static final Board MEGA = new Board("mega", "Arduino Mega", "atmelavr", List.of("arduino"));
    private static final Board ESP = new Board("esp32dev", "Espressif ESP32", "espressif32", List.of("espidf", "arduino"));
    private static final Board OLD = new Board("8052ah", "8052AH", "intel_mcs51", List.of());

    @Rule
    public final TemporaryFolder temp = new TemporaryFolder();

    @Test
    public void boardsFrameworksAndExamplesFollowTheChoice() throws Exception {
        List<ArduinoExample> examples = ArduinoExamples.all();
        SwingUtilities.invokeAndWait(() -> {
            SetupPanel panel = new SetupPanel();
            panel.setLocation(temp.getRoot());
            panel.setExamples(examples);
            assertFalse("still loading", panel.hasBoard());

            panel.setBoards(List.of(OLD, MEGA, UNO, ESP));
            assertEquals(UNO, panel.request().board());
            assertEquals("arduino", panel.request().framework());
            assertNull(panel.request().example());

            combo(panel, 3).setSelectedItem(examples.get(1));
            assertEquals(examples.get(1), panel.request().example());

            combo(panel, 0).setSelectedItem("espressif32");
            assertEquals(ESP, panel.request().board());
            assertEquals("arduino", panel.request().framework());
            combo(panel, 2).setSelectedItem("espidf");
            assertNull("no Arduino sketch for another framework", panel.request().example());

            combo(panel, 0).setSelectedItem("intel_mcs51");
            assertEquals(OLD, panel.request().board());
            assertNull(panel.request().framework());
        });
    }

    @Test
    public void refusesAFolderThatIsInUse() throws Exception {
        File used = temp.newFolder("PlatformIOProject");
        SwingUtilities.invokeAndWait(() -> {
            SetupPanel panel = new SetupPanel();
            panel.setLocation(temp.getRoot());
            assertNull("takes a free name", panel.problem());
            assertEquals("PlatformIOProject1", nameField(panel).getText());
            nameField(panel).setText("PlatformIOProject");
            assertNull("empty folder", panel.problem());
            try {
                assertTrue(new File(used, "a.txt").createNewFile());
            } catch (IOException ex) {
                throw new AssertionError(ex);
            }
            assertNotNull(panel.problem());
            nameField(panel).setText("a/b");
            assertNotNull(panel.problem());
            nameField(panel).setText("");
            assertNotNull(panel.problem());
        });
    }

    private static JTextField nameField(Container panel) {
        return (JTextField) Stream.of(panel.getComponents()).filter(JTextField.class::isInstance).findFirst().orElseThrow();
    }

    /** The combo boxes from top to bottom: platform, board, framework, example. */
    private static JComboBox<?> combo(Container panel, int index) {
        int found = 0;
        for (Component c : panel.getComponents()) {
            if (c instanceof JComboBox<?> combo && found++ == index) {
                return combo;
            }
        }
        throw new AssertionError();
    }
}
