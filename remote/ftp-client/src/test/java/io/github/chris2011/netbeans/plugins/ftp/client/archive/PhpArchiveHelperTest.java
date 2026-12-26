package io.github.chris2011.netbeans.plugins.ftp.client.archive;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import org.junit.Test;

public class PhpArchiveHelperTest {

    @Test
    public void relativePathFromWebRoot() {
        assertEquals(".", PhpArchiveHelper.relativePath("/example.com", "/example.com"));
        assertEquals("a/b", PhpArchiveHelper.relativePath("/example.com", "/example.com/a/b"));
        assertEquals("../data", PhpArchiveHelper.relativePath("/example.com", "/data"));
        assertEquals("../../x", PhpArchiveHelper.relativePath("/www/site", "/x"));
        assertEquals("www", PhpArchiveHelper.relativePath("/", "/www"));
        assertEquals("a", PhpArchiveHelper.relativePath("example.com/", "/example.com/a/"));
    }

    @Test
    public void extractableFormats() {
        assertTrue(PhpArchiveHelper.canExtract("site.ZIP"));
        assertTrue(PhpArchiveHelper.canExtract("backup.tar.gz"));
        assertTrue(PhpArchiveHelper.canExtract("dump.sql.gz"));
        assertFalse(PhpArchiveHelper.canExtract("a.7z"));
        assertFalse(PhpArchiveHelper.canExtract("a.tar.xz"));
        assertFalse(PhpArchiveHelper.supports(RemoteArchiver.Format.TAR_XZ));
        assertTrue(PhpArchiveHelper.supports(RemoteArchiver.Format.ZIP));
    }

    @Test
    public void helperTemplateHasTokenPlaceholderAndSelfDelete() throws Exception {
        try (InputStream in = PhpArchiveHelper.class.getResourceAsStream("archive-helper.php")) {
            assertNotNull(in);
            String php = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            assertTrue(php.contains("'@@TOKEN@@'"));
            assertTrue(php.contains("hash_equals(NBFTP_TOKEN"));
            assertTrue(php.contains("@unlink(__FILE__)"));
        }
    }
}
