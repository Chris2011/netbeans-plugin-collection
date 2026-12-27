package io.github.chris2011.netbeans.plugins.nbsshfs.fileops;

/** Immutable value object representing a file or directory on the remote host. */
public final class RemoteFileObject {

    private final String  name;
    private final String  path;
    private final boolean directory;

    public RemoteFileObject(String name, String path, boolean directory) {
        this.name      = name;
        this.path      = path;
        this.directory = directory;
    }

    public String  getName()        { return name; }
    public String  getPath()        { return path; }
    public boolean isDirectory()    { return directory; }
}
