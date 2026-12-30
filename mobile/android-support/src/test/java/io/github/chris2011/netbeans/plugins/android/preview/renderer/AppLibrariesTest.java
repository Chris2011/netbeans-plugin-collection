package io.github.chris2011.netbeans.plugins.android.preview.renderer;

import java.io.File;
import java.nio.file.Files;
import java.util.List;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;

/** The classes R that only a build of the app would create. */
public class AppLibrariesTest {

    @Rule
    public TemporaryFolder folder = new TemporaryFolder();

    @Test
    public void createsR() throws Exception {
        File symbols = folder.newFile("r.txt");
        Files.write(symbols.toPath(), List.of("com.example", "attr size", "attr color", "string title", "styleable Box color size"));
        File list = folder.newFile("list.txt");
        Files.writeString(list.toPath(), "symbols " + symbols.getPath());

        AppLibraries libraries = AppLibraries.read(list.toPath());
        Class<?> attributes = libraries.loadClass("com.example.R$attr");
        Class<?> styleable = libraries.loadClass("com.example.R$styleable");
        int color = attributes.getField("color").getInt(null);
        int size = attributes.getField("size").getInt(null);
        assertArrayEquals(new int[]{color, size}, (int[]) styleable.getField("Box").get(null));
        assertEquals(1, styleable.getField("Box_size").getInt(null));
        assertEquals("size", libraries.ids.find(size).getName());
        assertEquals("title", libraries.ids.find(libraries.loadClass("com.example.R$string").getField("title").getInt(null)).getName());
    }
}
