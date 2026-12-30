package io.github.chris2011.netbeans.plugins.android.devices;

import java.util.List;
import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class RemoteEntryTest {

    @Test
    public void readsWhatLsPrints() {
        String output = """
                total 52
                drwxrws--- 2 u0_a120 media_rw  4096 2026-05-01 10:02 My Pictures
                -rw-rw---- 1 u0_a120 media_rw 12345 2026-05-01 10:03 a  b.db
                lrw-r--r-- 1 root    root        21 2009-01-01 00:00 sdcard -> /storage/self/primary
                crw-rw-rw- 1 root    root    1,   3 2026-05-01 10:00 null
                d?????????   ? ?      ?             ?                ? secret
                ls: /x: Permission denied
                """;
        assertEquals(List.of(new RemoteEntry('d', 4096, "2026-05-01 10:02", "My Pictures"),
                new RemoteEntry('-', 12345, "2026-05-01 10:03", "a  b.db"),
                new RemoteEntry('l', 21, "2009-01-01 00:00", "sdcard"),
                new RemoteEntry('c', 3, "2026-05-01 10:00", "null")), RemoteEntry.parse(output));
    }
}
