package io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.notebook;

import io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.notebook.Notebook.Cell;
import java.awt.EventQueue;
import java.net.URL;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import javax.swing.DefaultComboBoxModel;
import javax.swing.UIManager;
import org.openide.util.NbBundle.Messages;

/** A notebook as in Jupyter: the bar with the commands and the cells, one below the other. */
@Messages({
    "MSG_Idle=No cell is running",
    "MSG_Busy=Cells are running"
})
public class NotebookPanel extends javax.swing.JPanel implements CellPanel.Listener {

    /** What the panel cannot do itself. */
    interface Actions {

        /** The notebook has another text now. */
        void changed();

        void run(List<Cell> cells);

        /** The variables are gone afterwards. */
        void stop();
    }

    private static final List<String> TYPES = List.of("code", "markdown", "raw"); // NOI18N

    private final transient Actions actions;
    private final transient URL folder;
    private transient Notebook notebook;
    private CellPanel active;
    private transient Cell copied;
    private boolean selecting;

    /** @param folder of the notebook, may be null */
    NotebookPanel(URL folder, Actions actions) {
        this.actions = actions;
        this.folder = folder;
        initComponents();
        cells.setBackground(UIManager.getColor("TextArea.background"));
        typeBox.setModel(new DefaultComboBoxModel<>(new String[]{"Code", "Markdown", "Raw"}));
        typeBox.addActionListener(e -> changeType());
        Command.decorate(insertButton, "insert", () -> insertCell(1, null));
        Command.CUT.decorate(cutButton, this::perform);
        Command.COPY.decorate(copyButton, this::perform);
        Command.PASTE.decorate(pasteButton, this::perform);
        Command.decorate(runButton, "run", () -> perform(Command.RUN_AND_NEXT));
        Command.decorate(stopButton, "stop", actions::stop);
        Command.decorate(restartButton, "restart", actions::stop);
        Command.decorate(runAllButton, "run_all", this::runAll);
        setRunning(false);
    }

    Notebook notebook() {
        return notebook;
    }

    /** Keeps the editors when only texts are different, for the caret. */
    void show(Notebook changed) {
        List<CellPanel> old = panels();
        boolean same = notebook != null && old.size() == changed.cells().size() && IntStream.range(0, old.size())
                .allMatch(i -> old.get(i).cell().type().equals(changed.cells().get(i).type()));
        if (same) {
            for (int i = 0; i < old.size(); i++) {
                Cell cell = old.get(i).cell();
                cell.take(changed.cells().get(i));
                changed.cells().set(i, cell);
                old.get(i).showSource();
                old.get(i).showOutput();
            }
        }
        int index = active == null ? 0 : old.indexOf(active);
        notebook = changed;
        if (!same) {
            showCells();
            activate(index);
        }
        showMessage(" ");
    }

    void showMessage(String text) {
        status.setText(text.lines().findFirst().orElse(" "));
        status.setToolTipText(text.isBlank() ? null : text);
    }

    /** The circle beside the name of the language is full while cells run. */
    final void setRunning(boolean running) {
        stopButton.setEnabled(running);
        kernel.setText(".NET (C#) " + (running ? "\u25cf" : "\u25cb"));
        kernel.setToolTipText(running ? Bundle.MSG_Busy() : Bundle.MSG_Idle());
    }

    /** @return null when the cell is no longer there */
    CellPanel panelOf(Cell cell) {
        return panels().stream().filter(p -> p.cell() == cell).findFirst().orElse(null);
    }

    /** The active cell gets the keys. */
    void focus() {
        if (active != null) {
            active.select();
        }
    }

    private List<CellPanel> panels() {
        return Stream.of(cells.getComponents()).map(CellPanel.class::cast).toList();
    }

    private void showCells() {
        List<CellPanel> old = panels();
        cells.removeAll();
        for (Cell cell : notebook.cells()) {
            cells.add(old.stream().filter(p -> p.cell() == cell).findFirst().orElseGet(() -> new CellPanel(cell, folder, this)));
        }
        cells.revalidate();
        cells.repaint();
    }

    /** @return null without cells */
    private CellPanel activate(int index) {
        List<CellPanel> all = panels();
        CellPanel panel = all.isEmpty() ? null : all.get(Math.max(0, Math.min(index, all.size() - 1)));
        selected(panel);
        return panel;
    }

    @Override
    public void selected(CellPanel panel) {
        if (panel == active) {
            return;
        }
        if (active != null) {
            active.setActive(false);
        }
        active = panel;
        if (panel != null) {
            panel.setActive(true);
            selecting = true;
            typeBox.setSelectedIndex(Math.max(0, TYPES.indexOf(panel.cell().type())));
            selecting = false;
            EventQueue.invokeLater(() -> cells.scrollRectToVisible(panel.getBounds())); // after the layout
        }
    }

    @Override
    public void changed() {
        actions.changed();
    }

    @Override
    public void perform(CellPanel panel, Command command) {
        selected(panel);
        perform(command);
    }

    private void perform(Command command) {
        if (notebook == null || active == null && command != Command.PASTE) {
            return;
        }
        int index = active == null ? 0 : notebook.cells().indexOf(active.cell());
        switch (command) {
            case RUN -> run();
            case RUN_AND_NEXT -> {
                run();
                if (index + 1 == notebook.cells().size()) {
                    insertCell(1, null);
                } else {
                    activate(index + 1).select();
                }
            }
            case RUN_AND_INSERT -> {
                run();
                insertCell(1, null);
            }
            case SELECT -> active.select();
            case EDIT -> active.edit();
            case PREVIOUS -> activate(index - 1).select();
            case NEXT -> activate(index + 1).select();
            case ABOVE -> insertCell(0, null);
            case BELOW -> insertCell(1, null);
            case CUT -> {
                copied = active.cell().copy();
                removeCell(index);
            }
            case COPY -> copied = active.cell().copy();
            case PASTE -> {
                if (copied != null) {
                    insertCell(1, copied);
                }
            }
            case DUPLICATE -> insertCell(1, active.cell().copy());
            case DELETE -> removeCell(index);
            case UP, DOWN -> moveCell(index, index + (command == Command.UP ? -1 : 1));
            case CODE, MARKDOWN, RAW -> typeBox.setSelectedIndex(command.ordinal() - Command.CODE.ordinal());
        }
    }

    private void run() {
        active.setEditing(false);
        active.select();
        actions.run(List.of(active.cell()));
    }

    /** As Jupyter does it: with a new session. */
    private void runAll() {
        if (notebook != null) {
            actions.stop();
            panels().forEach(p -> p.setEditing(false));
            actions.run(List.copyOf(notebook.cells()));
        }
    }

    /** @param offset 0 above the active cell, 1 below; without a source the new cell is empty and gets the caret */
    private void insertCell(int offset, Cell source) {
        if (notebook == null) {
            return; // the file is no notebook
        }
        int index = active == null ? 0 : notebook.cells().indexOf(active.cell()) + offset;
        notebook.insert(index, source);
        showCells();
        CellPanel panel = activate(index);
        if (source == null) {
            panel.edit();
        } else {
            panel.select();
        }
        actions.changed();
    }

    private void removeCell(int index) {
        notebook.cells().remove(index);
        showCells();
        CellPanel next = activate(index);
        if (next != null) {
            next.select();
        }
        actions.changed();
    }

    private void moveCell(int index, int target) {
        if (target >= 0 && target < notebook.cells().size()) {
            notebook.cells().add(target, notebook.cells().remove(index));
            showCells();
            active.select();
            actions.changed();
        }
    }

    /** The panel of a cell has a fixed type, so it gets a new one. */
    private void changeType() {
        String type = TYPES.get(typeBox.getSelectedIndex());
        if (!selecting && active != null && !active.cell().type().equals(type)) {
            int index = notebook.cells().indexOf(active.cell());
            active.cell().setType(type);
            cells.remove(active);
            showCells();
            activate(index).select();
            actions.changed();
        }
    }

    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {
        top = new javax.swing.JPanel();
        bar = new javax.swing.JToolBar();
        insertButton = new javax.swing.JButton();
        cutButton = new javax.swing.JButton();
        copyButton = new javax.swing.JButton();
        pasteButton = new javax.swing.JButton();
        runButton = new javax.swing.JButton();
        stopButton = new javax.swing.JButton();
        restartButton = new javax.swing.JButton();
        runAllButton = new javax.swing.JButton();
        typeBox = new javax.swing.JComboBox<>();
        kernel = new javax.swing.JLabel();
        scroll = new javax.swing.JScrollPane();
        cells = new io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.notebook.CellList();
        status = new javax.swing.JLabel();

        setLayout(new java.awt.BorderLayout());

        top.setLayout(new java.awt.BorderLayout());

        bar.setFloatable(false);
        bar.setOpaque(false);
        bar.add(insertButton);

        bar.add(cutButton);

        bar.add(copyButton);

        bar.add(pasteButton);

        bar.add(runButton);

        bar.add(stopButton);

        bar.add(restartButton);

        bar.add(runAllButton);

        typeBox.setToolTipText(org.openide.util.NbBundle.getMessage(NotebookPanel.class, "NotebookPanel.typeBox.tip"));
        typeBox.setFocusable(false);
        bar.add(typeBox);

        top.add(bar, java.awt.BorderLayout.LINE_START);

        kernel.setBorder(javax.swing.BorderFactory.createEmptyBorder(4, 6, 4, 10));
        top.add(kernel, java.awt.BorderLayout.LINE_END);

        add(top, java.awt.BorderLayout.NORTH);

        scroll.setViewportView(cells);

        add(scroll, java.awt.BorderLayout.CENTER);

        status.setText(" ");
        status.setBorder(javax.swing.BorderFactory.createEmptyBorder(4, 6, 4, 6));
        add(status, java.awt.BorderLayout.SOUTH);
    }// </editor-fold>//GEN-END:initComponents

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JToolBar bar;
    private io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.notebook.CellList cells;
    private javax.swing.JButton copyButton;
    private javax.swing.JButton cutButton;
    private javax.swing.JButton insertButton;
    private javax.swing.JLabel kernel;
    private javax.swing.JButton pasteButton;
    private javax.swing.JButton restartButton;
    private javax.swing.JButton runAllButton;
    private javax.swing.JButton runButton;
    private javax.swing.JScrollPane scroll;
    private javax.swing.JLabel status;
    private javax.swing.JButton stopButton;
    private javax.swing.JPanel top;
    private javax.swing.JComboBox<String> typeBox;
    // End of variables declaration//GEN-END:variables
}
