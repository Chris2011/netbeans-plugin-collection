package io.github.chris2011.netbeans.plugins.runnpmtasks.task;

/**
 *
 * @author Chrizzly
 */
public class Task {
    private final String name;
    private final int lineNumber;

    public Task(String name, int lineNumber) {
        this.name = name;
        this.lineNumber = lineNumber;
    }

    public String getName() {
        return name;
    }

    public int getLineNumber() {
        return lineNumber;
    }
}

