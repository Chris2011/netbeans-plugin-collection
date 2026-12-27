package io.github.chris2011.netbeans.plugins.runnpmtasks.task;

import java.util.List;

public interface ITaskProcessor {

    List<Task> getTasks();

    void updateTasksList(String text);

    void runTask(String task);

    void debugTask(String task);
}
