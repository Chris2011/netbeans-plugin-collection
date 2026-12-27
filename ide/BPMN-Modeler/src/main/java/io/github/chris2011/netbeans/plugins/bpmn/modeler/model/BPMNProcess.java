package io.github.chris2011.netbeans.plugins.bpmn.modeler.model;

import java.util.ArrayList;
import java.util.List;

/**
 * Simple BPMN Process model
 */
public class BPMNProcess {

    private String id;
    private String name;
    private List<BPMNTask> tasks = new ArrayList<>();
    private List<BPMNStartEvent> startEvents = new ArrayList<>();
    private List<BPMNEndEvent> endEvents = new ArrayList<>();

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public List<BPMNTask> getTasks() {
        return tasks;
    }

    public void setTasks(List<BPMNTask> tasks) {
        this.tasks = tasks;
    }

    public List<BPMNStartEvent> getStartEvents() {
        return startEvents;
    }

    public void setStartEvents(List<BPMNStartEvent> startEvents) {
        this.startEvents = startEvents;
    }

    public List<BPMNEndEvent> getEndEvents() {
        return endEvents;
    }

    public void setEndEvents(List<BPMNEndEvent> endEvents) {
        this.endEvents = endEvents;
    }
}
