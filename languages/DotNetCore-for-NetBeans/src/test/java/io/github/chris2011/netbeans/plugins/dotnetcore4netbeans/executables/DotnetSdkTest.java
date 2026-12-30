package io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.executables;

import java.util.List;
import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class DotnetSdkTest {

    @Test
    public void findsTheNewestSdk() {
        assertEquals(10, DotnetSdk.newest(List.of("9.0.305 [C:\\dotnet\\sdk]", "10.0.100-rc.1 [C:\\dotnet\\sdk]")));
        assertEquals(0, DotnetSdk.newest(List.of()));
    }
}
