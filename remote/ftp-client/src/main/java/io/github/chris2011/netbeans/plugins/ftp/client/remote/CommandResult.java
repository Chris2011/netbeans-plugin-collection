package io.github.chris2011.netbeans.plugins.ftp.client.remote;

/**
 * Result of a shell command executed on the remote server.
 */
public record CommandResult(int exitCode, String stdout, String stderr) {

    public boolean isSuccess() {
        return exitCode == 0;
    }

    /**
     * @return stderr if present, otherwise stdout (trimmed)
     */
    public String output() {
        String err = stderr == null ? "" : stderr.trim();
        if (!err.isEmpty()) {
            return err;
        }
        return stdout == null ? "" : stdout.trim();
    }
}
