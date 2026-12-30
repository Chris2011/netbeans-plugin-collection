package io.github.chris2011.netbeans.plugins.serialmonitor;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import io.github.chris2011.netbeans.plugins.serialmonitor.PortSettings.FlowControl;
import io.github.chris2011.netbeans.plugins.serialmonitor.PortSettings.Parity;
import io.github.chris2011.netbeans.plugins.serialmonitor.SerialPorts.Port;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.prefs.Preferences;
import javax.swing.SwingUtilities;
import org.junit.Test;

public class SerialMonitorConfigPanelTest {

    private static final Port UNO = new Port("COM5", "Arduino Uno");
    private static final Port ESP = new Port("COM7", "CP2102");

    /** Every value must have an item in the form, also parity and stop bits, which were swapped once. */
    @Test
    public void returnsWhatItShows() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            SerialMonitorConfigPanel panel = new SerialMonitorConfigPanel();
            for (FlowControl flow : FlowControl.values()) {
                for (Parity parity : Parity.values()) {
                    PortSettings s = new PortSettings("COM7", 115200, flow, 7, parity, 2);
                    panel.show(s, List.of(UNO, ESP));
                    assertEquals(s, panel.settings());
                }
            }
        });
    }

    @Test
    public void followsThePortsWhileOpen() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            AtomicBoolean valid = new AtomicBoolean(true);
            SerialMonitorConfigPanel panel = new SerialMonitorConfigPanel();
            panel.show(PortSettings.DEFAULT, List.of());
            panel.setValidListener(valid::set);
            assertFalse(valid.get());
            panel.setPorts(List.of(ESP));
            assertTrue(valid.get());
            panel.setPorts(List.of(UNO, ESP));
            assertEquals("keeps the choice", "COM7", panel.settings().port());
            panel.setPorts(List.of());
            assertFalse(valid.get());
        });
    }

    @Test
    public void settingsSurviveARestart() throws Exception {
        Preferences prefs = Preferences.userRoot().node("serial-monitor-test");
        try {
            assertEquals(PortSettings.DEFAULT, PortSettings.load(prefs));
            PortSettings s = new PortSettings("COM7", 74880, FlowControl.XONXOFF_IN, 7, Parity.EVEN, 2);
            s.save(prefs);
            assertEquals(s, PortSettings.load(prefs));
        } finally {
            prefs.removeNode();
        }
    }
}
