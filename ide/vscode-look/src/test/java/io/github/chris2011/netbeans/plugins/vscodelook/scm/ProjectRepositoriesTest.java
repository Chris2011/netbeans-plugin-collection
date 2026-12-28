package io.github.chris2011.netbeans.plugins.vscodelook.scm;

import static org.junit.Assert.assertEquals;

import java.io.File;
import java.util.List;
import java.util.Set;
import org.junit.Test;

/** Which folders have uncommitted changes. */
public class ProjectRepositoriesTest {

    private static GitChanges.Entry entry(File root, String path) {
        return new GitChanges.Entry(new File(root, path), path, 'M');
    }

    @Test
    public void foldersUpToTheRepository() {
        File all = new File("/work/all");
        File other = new File("/work/other");
        Set<File> changed = ProjectRepositories.changedFolders(List.of(
                new GitChanges.State(all, "main", List.of(entry(all, "ide/one/src/A.java")), List.of(entry(all, "ide/one/pom.xml"))),
                new GitChanges.State(other, "main", List.of(), List.of()),
                new GitChanges.State(new File("/work/slow"), "main", "Reading the changes")));
        assertEquals(Set.of(all, new File(all, "ide"), new File(all, "ide/one"), new File(all, "ide/one/src")), changed);
    }
}
