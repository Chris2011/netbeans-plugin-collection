package io.github.chris2011.netbeans.plugins.ftp.client.archive;

import io.github.chris2011.netbeans.plugins.ftp.client.remote.RemoteClient;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class RemoteArchiverTest {

    @Test
    public void quoteEscapesSingleQuotes() {
        assertEquals("'a b'", RemoteArchiver.quote("a b"));
        assertEquals("'it'\\''s'", RemoteArchiver.quote("it's"));
        assertEquals("'$(rm -rf x)'", RemoteArchiver.quote("$(rm -rf x)"));
    }

    @Test
    public void detectsArchives() {
        assertTrue(RemoteArchiver.isArchive("site.tar.gz"));
        assertTrue(RemoteArchiver.isArchive("SITE.ZIP"));
        assertTrue(RemoteArchiver.isArchive("a.tgz"));
        assertTrue(RemoteArchiver.isArchive("dump.sql.gz"));
        assertFalse(RemoteArchiver.isArchive("index.php"));
    }

    @Test
    public void childPathJoinsWithOneSlash() {
        assertEquals("/a", RemoteClient.childPath("/", "a"));
        assertEquals("/x/a", RemoteClient.childPath("/x", "a"));
        assertEquals("/x/a", RemoteClient.childPath("/x/", "a"));
    }
}
