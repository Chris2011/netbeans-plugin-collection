package io.github.chris2011.netbeans.plugins.runnpmtasks;

import io.github.chris2011.netbeans.plugins.runnpmtasks.task.ITaskProcessor;
import io.github.chris2011.netbeans.plugins.runnpmtasks.task.Task;
import java.awt.event.ActionEvent;
import javax.swing.Icon;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import org.openide.util.ImageUtilities;
import org.openide.util.RequestProcessor;

/**
 * Popup menu for running and debugging tasks.
 */
public class ActionPopup {

    private final ITaskProcessor taskProcessor;
    private static final RequestProcessor RP = new RequestProcessor("TaskProcessor", 1, true);

    public ActionPopup(ITaskProcessor taskProcessor) {
        this.taskProcessor = taskProcessor;
    }

    public JPopupMenu createPopupMenu(Task task) {
        Icon runIcon = ImageUtilities.loadImageIcon("org/netbeans/modules/project/ui/resources/runProject.png", false);
        Icon debugIcon = ImageUtilities.loadImageIcon("org/netbeans/modules/debugger/resources/debugProject.png", false);

        JPopupMenu popupMenu = new JPopupMenu();
        JMenuItem runItem = new JMenuItem("Run '" + task.getName() + "' task", runIcon);
        JMenuItem debugItem = new JMenuItem("Debug '" + task.getName() + "' task", debugIcon);

        // Verwende executeItem für die Ausführung von "Run" und "Debug"
        runItem.addActionListener((ActionEvent e) -> {
            System.out.println("Running task: " + task.getName());
            executeItem(taskProcessor, task.getName(), false);  // Run task
        });

        debugItem.addActionListener((ActionEvent e) -> {
            System.out.println("Debugging task: " + task.getName());
            executeItem(taskProcessor, task.getName(), true);  // Debug task
        });

        popupMenu.add(runItem);
//        popupMenu.add(debugItem);

        return popupMenu;
    }

    public static void executeItem(final ITaskProcessor taskProcessor, final String taskName, final boolean debug) {
        Runnable runnable = () -> {
            if (debug) {
                taskProcessor.debugTask(taskName);
            } else {
                taskProcessor.runTask(taskName);
            }
        };
        RP.post(runnable);
    }
}
