package io.github.chris2011.netbeans.plugins.bpmn.modeler.model;

/**
 * Simple BPMN Task model
 */
public class BPMNTask {

    private String id;
    private String name;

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
}
