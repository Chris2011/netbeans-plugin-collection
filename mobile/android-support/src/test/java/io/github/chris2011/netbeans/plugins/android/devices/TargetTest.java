package io.github.chris2011.netbeans.plugins.android.devices;

import io.github.chris2011.netbeans.plugins.android.devices.Target.Status;
import io.github.chris2011.netbeans.plugins.android.sdk.Adb.Device;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class TargetTest {

    @Test
    public void joinsDevicesAndEmulators() {
        List<Device> devices = List.of(new Device("emulator-5554", "device", "sdk"), new Device("emulator-5556", "offline", "sdk"),
                new Device("R58", "device", "Galaxy"), new Device("R59", "unauthorized", "R59"));
        assertEquals(List.of(new Target("Pixel", true, "emulator-5554", Status.READY), new Target("Tablet", true, "emulator-5556", Status.STARTING),
                new Target("Galaxy", false, "R58", Status.STARTING), new Target("R59", false, "R59", Status.UNAUTHORIZED),
                new Target("Old", true, null, Status.OFF), new Target("Wear", true, null, Status.STARTING)),
                Target.of(List.of("Old", "Pixel", "Tablet", "Wear"), devices, Map.of("emulator-5554", "Pixel", "emulator-5556", "Tablet"),
                        Set.of("Wear"), Set.of("emulator-5554")));
    }
}
