package io.github.chris2011.netbeans.plugins.android.sdk;

import io.github.chris2011.netbeans.plugins.android.sdk.Adb.Device;
import java.util.List;
import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class AdbTest {

    @Test
    public void readsDevices() {
        String output = """
                * daemon started successfully
                List of devices attached
                emulator-5554          device product:sdk_gphone64_x86_64 model:sdk_gphone64_x86_64 device:emu64xa transport_id:1
                R58M123                unauthorized usb:1-1 transport_id:2

                """;
        assertEquals(List.of(new Device("emulator-5554", "device", "sdk gphone64 x86 64"), new Device("R58M123", "unauthorized", "R58M123")),
                Adb.parseDevices(output));
    }

    @Test
    public void quotesForTheShell() {
        assertEquals("'a b'\\''c; rm'", Adb.quote("a b'c; rm"));
    }
}
