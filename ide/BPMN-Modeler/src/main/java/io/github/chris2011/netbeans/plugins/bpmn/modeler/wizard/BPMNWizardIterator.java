package io.github.chris2011.netbeans.plugins.bpmn.modeler.wizard;

import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.Set;
import javax.swing.event.ChangeListener;
import org.openide.WizardDescriptor;
import org.openide.filesystems.FileObject;
import org.openide.loaders.DataObject;
import org.openide.loaders.TemplateWizard;
import org.openide.util.NbBundle.Messages;

/**
 * Wizard for creating new BPMN files
 */
@Messages({
    "LBL_CreateBPMNFile=New BPMN Diagram"
})
public class BPMNWizardIterator implements TemplateWizard.Iterator {

    private int index;
    private WizardDescriptor.Panel[] panels;
    private WizardDescriptor wiz;

    public static BPMNWizardIterator create() {
        return new BPMNWizardIterator();
    }

    @Override
    public Set instantiate(TemplateWizard wizard) throws IOException {
        FileObject dir = wizard.getTargetFolder().getPrimaryFile();
        String targetName = wizard.getTargetName();

        FileObject template = wizard.getTemplate().getPrimaryFile();
        FileObject newFile = dir.createData(targetName, "bpmn");

        // Create a simple BPMN template
        try (OutputStream os = newFile.getOutputStream();
             OutputStreamWriter writer = new OutputStreamWriter(os, StandardCharsets.UTF_8)) {
            writer.write(createBPMNTemplate());
        }

        return Collections.singleton(DataObject.find(newFile));
    }

    private String createBPMNTemplate() {
        return """
               <?xml version="1.0" encoding="UTF-8"?>
               <definitions xmlns="http://www.omg.org/spec/BPMN/20100524/MODEL"
                            xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
                            xmlns:bpmndi="http://www.omg.org/spec/BPMN/20100524/DI"
                            xmlns:dc="http://www.omg.org/spec/DD/20100524/DC"
                            targetNamespace="http://bpmn.io/schema/bpmn"
                            id="Definitions_1">
                 <process id="Process_1" isExecutable="false">
                   <startEvent id="StartEvent_1" name="Start"/>
                 </process>
               </definitions>
               """;
    }

    @Override
    public void initialize(TemplateWizard wizard) {
        this.wiz = wizard;
        index = 0;
        panels = createPanels();
    }

    @Override
    public void uninitialize(TemplateWizard wizard) {
        panels = null;
    }

    @Override
    public WizardDescriptor.Panel current() {
        return panels[index];
    }

    @Override
    public String name() {
        return "";
    }

    @Override
    public boolean hasNext() {
        return index < panels.length - 1;
    }

    @Override
    public boolean hasPrevious() {
        return index > 0;
    }

    @Override
    public void nextPanel() {
        if (!hasNext()) {
            throw new IllegalStateException();
        }
        index++;
    }

    @Override
    public void previousPanel() {
        if (!hasPrevious()) {
            throw new IllegalStateException();
        }
        index--;
    }

    @Override
    public void addChangeListener(ChangeListener l) {
    }

    @Override
    public void removeChangeListener(ChangeListener l) {
    }

    private WizardDescriptor.Panel[] createPanels() {
        return new WizardDescriptor.Panel[]{
            ((TemplateWizard) wiz).targetChooser()
        };
    }

    private String[] createSteps() {
        return new String[]{
            Bundle.LBL_CreateBPMNFile()
        };
    }
}
