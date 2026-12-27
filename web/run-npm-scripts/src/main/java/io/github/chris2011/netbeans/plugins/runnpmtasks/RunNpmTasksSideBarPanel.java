package io.github.chris2011.netbeans.plugins.runnpmtasks;

import java.awt.BorderLayout;
import javax.swing.JPanel;
import javax.swing.text.JTextComponent;
import io.github.chris2011.netbeans.plugins.runnpmtasks.task.ITaskProcessor;

/**
 * Sidebar Panel to display task-related UI elements.
 */
public class RunNpmTasksSideBarPanel extends JPanel {

    public RunNpmTasksSideBarPanel(JTextComponent target, ITaskProcessor taskProcessor) {
        super(new BorderLayout());
        add(new DrawingPanel(target, taskProcessor));
    }
}
