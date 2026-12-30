package io.github.chris2011.netbeans.plugins.android.sdk;

import java.io.File;
import java.util.List;
import java.util.Map;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class AndroidSdkTest {

    @Rule
    public TemporaryFolder folder = new TemporaryFolder();

    @Test
    public void takesTheChosenSdkFirstAndSkipsFoldersThatAreNone() {
        File home = folder.getRoot();
        File chosen = sdk("chosen");
        File environment = sdk("environment");
        sdk("Android/Sdk");
        Map<String, String> variables = Map.of("ANDROID_HOME", environment.getPath());
        assertEquals(chosen, AndroidSdk.find(chosen.getPath(), variables, home).folder());
        assertEquals(environment, AndroidSdk.find("missing", variables, home).folder());
        assertEquals(new File(home, "Android/Sdk"), AndroidSdk.find("", Map.of(), home).folder());
        assertNull(AndroidSdk.find("", Map.of(), new File(home, "other")));
    }

    @Test
    public void listsSystemImages() {
        File sdk = sdk("sdk");
        assertTrue(new File(sdk, "system-images/android-35/google_apis/x86_64").mkdirs());
        assertEquals(List.of("system-images;android-35;google_apis;x86_64"), new AndroidSdk(sdk).systemImages());
    }

    private File sdk(String name) {
        File sdk = new File(folder.getRoot(), name);
        assertTrue(new File(sdk, "platform-tools").mkdirs());
        return sdk;
    }
}
