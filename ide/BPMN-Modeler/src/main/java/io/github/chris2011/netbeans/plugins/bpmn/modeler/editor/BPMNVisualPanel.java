package io.github.chris2011.netbeans.plugins.bpmn.modeler.editor;

import io.github.chris2011.netbeans.plugins.bpmn.modeler.parser.BPMNParser;
import io.github.chris2011.netbeans.plugins.bpmn.modeler.scene.BPMNModelerScene;
import io.github.chris2011.netbeans.plugins.bpmn.modeler.widget.*;
import java.awt.BorderLayout;
import java.awt.Point;
import java.awt.event.ActionEvent;
import java.io.InputStream;
import java.util.Map;
import javax.swing.*;
import org.netbeans.api.visual.widget.Widget;
import org.openide.filesystems.FileObject;
import org.openide.util.NbBundle.Messages;

/**
 * Visual panel for BPMN diagram editing
 */
@Messages({
    "LBL_AddStartEvent=Add Start Event",
    "LBL_AddEndEvent=Add End Event",
    "LBL_AddTask=Add Task",
    "LBL_AddGateway=Add Gateway"
})
public class BPMNVisualPanel extends JPanel {

    private BPMNModelerScene scene;
    private JScrollPane scrollPane;
    private JToolBar toolbar;
    private FileObject bpmnFile;

    public BPMNVisualPanel() {
        initComponents();
    }

    public BPMNVisualPanel(FileObject bpmnFile) {
        this.bpmnFile = bpmnFile;
        initComponents();
        loadBPMNFile();
    }

    private void initComponents() {
        setLayout(new BorderLayout());

        // Create scene
        scene = new BPMNModelerScene();

        // Create scroll pane for scene
        scrollPane = new JScrollPane(scene.createView());
        add(scrollPane, BorderLayout.CENTER);

        // Create toolbar
        toolbar = createToolbar();
        add(toolbar, BorderLayout.NORTH);
    }

    private JToolBar createToolbar() {
        JToolBar tb = new JToolBar();
        tb.setFloatable(false);

        // Add Start Event button
        JButton startEventBtn = new JButton(Bundle.LBL_AddStartEvent());
        startEventBtn.addActionListener((ActionEvent e) -> {
            addStartEvent();
        });
        tb.add(startEventBtn);

        // Add End Event button
        JButton endEventBtn = new JButton(Bundle.LBL_AddEndEvent());
        endEventBtn.addActionListener((ActionEvent e) -> {
            addEndEvent();
        });
        tb.add(endEventBtn);

        // Add Task button
        JButton taskBtn = new JButton(Bundle.LBL_AddTask());
        taskBtn.addActionListener((ActionEvent e) -> {
            addTask();
        });
        tb.add(taskBtn);

        // Add Gateway button
        JButton gatewayBtn = new JButton(Bundle.LBL_AddGateway());
        gatewayBtn.addActionListener((ActionEvent e) -> {
            addGateway();
        });
        tb.add(gatewayBtn);

        return tb;
    }

    private int elementCounter = 0;

    private void addStartEvent() {
        BPMNStartEventWidget widget = new BPMNStartEventWidget(scene);
        widget.setPreferredLocation(new Point(100 + (elementCounter * 20), 100 + (elementCounter * 20)));
        scene.getMainLayer().addChild(widget);
        scene.validate();
        elementCounter++;
    }

    private void addEndEvent() {
        BPMNEndEventWidget widget = new BPMNEndEventWidget(scene);
        widget.setPreferredLocation(new Point(100 + (elementCounter * 20), 100 + (elementCounter * 20)));
        scene.getMainLayer().addChild(widget);
        scene.validate();
        elementCounter++;
    }

    private void addTask() {
        BPMNTaskWidget widget = new BPMNTaskWidget(scene);
        widget.setPreferredLocation(new Point(100 + (elementCounter * 20), 100 + (elementCounter * 20)));
        scene.getMainLayer().addChild(widget);
        scene.validate();
        elementCounter++;
    }

    private void addGateway() {
        BPMNGatewayWidget widget = new BPMNGatewayWidget(scene);
        widget.setPreferredLocation(new Point(100 + (elementCounter * 20), 100 + (elementCounter * 20)));
        scene.getMainLayer().addChild(widget);
        scene.validate();
        elementCounter++;
    }

    public BPMNModelerScene getScene() {
        return scene;
    }

    /**
     * Load and render BPMN file
     */
    private void loadBPMNFile() {
        if (bpmnFile == null) {
            return;
        }

        try (InputStream is = bpmnFile.getInputStream()) {
            BPMNParser parser = new BPMNParser();
            parser.parse(is);

            // Clear existing elements
            scene.getMainLayer().removeChildren();

            // Get elements and shapes
            Map<String, BPMNParser.BPMNElement> elements = parser.getElements();
            Map<String, BPMNParser.BPMNShape> shapes = parser.getShapes();

            // Create widgets for each element
            for (BPMNParser.BPMNElement element : elements.values()) {
                BPMNNodeWidget widget = createWidgetForElement(element);
                if (widget != null) {
                    // Get position from shape
                    BPMNParser.BPMNShape shape = shapes.get(element.getId());
                    if (shape != null) {
                        widget.setPreferredLocation(shape.getPosition());
                    } else {
                        // Default position if no shape info
                        widget.setPreferredLocation(new Point(100, 100));
                    }
                    scene.getMainLayer().addChild(widget);
                }
            }

            scene.validate();
            scrollPane.revalidate();
            scrollPane.repaint();

        } catch (Exception e) {
            e.printStackTrace();
            JOptionPane.showMessageDialog(this,
                "Error loading BPMN file: " + e.getMessage(),
                "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    /**
     * Create appropriate widget for BPMN element
     */
    private BPMNNodeWidget createWidgetForElement(BPMNParser.BPMNElement element) {
        switch (element.getType()) {
            case "startEvent":
                return new BPMNStartEventWidget(scene);
            case "endEvent":
                return new BPMNEndEventWidget(scene);
            case "task":
                BPMNTaskWidget task = new BPMNTaskWidget(scene);
                task.setTaskName(element.getName() != null && !element.getName().isEmpty()
                    ? element.getName() : "Task");
                return task;
            case "exclusiveGateway":
            case "parallelGateway":
            case "inclusiveGateway":
                return new BPMNGatewayWidget(scene);
            default:
                return null;
        }
    }

    public void setBPMNFile(FileObject file) {
        this.bpmnFile = file;
        loadBPMNFile();
    }
}
