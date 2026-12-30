package io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.notebook;

import java.awt.Cursor;
import java.util.function.Consumer;

/** The small buttons in the corner of the selected cell. */
public class CellActions extends javax.swing.JPanel {

    CellActions(Consumer<Command> commands) {
        initComponents();
        setOpaque(false);
        setCursor(Cursor.getDefaultCursor()); // it lies on the editor
        Command.DUPLICATE.decorate(duplicateButton, commands);
        Command.UP.decorate(upButton, commands);
        Command.DOWN.decorate(downButton, commands);
        Command.ABOVE.decorate(aboveButton, commands);
        Command.BELOW.decorate(belowButton, commands);
        Command.DELETE.decorate(deleteButton, commands);
    }

    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {
        bar = new javax.swing.JToolBar();
        duplicateButton = new javax.swing.JButton();
        upButton = new javax.swing.JButton();
        downButton = new javax.swing.JButton();
        aboveButton = new javax.swing.JButton();
        belowButton = new javax.swing.JButton();
        deleteButton = new javax.swing.JButton();

        setLayout(new java.awt.BorderLayout());

        bar.setFloatable(false);
        bar.setOpaque(false);
        bar.add(duplicateButton);

        bar.add(upButton);

        bar.add(downButton);

        bar.add(aboveButton);

        bar.add(belowButton);

        bar.add(deleteButton);

        add(bar, java.awt.BorderLayout.CENTER);
    }// </editor-fold>//GEN-END:initComponents

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton aboveButton;
    private javax.swing.JToolBar bar;
    private javax.swing.JButton belowButton;
    private javax.swing.JButton deleteButton;
    private javax.swing.JButton downButton;
    private javax.swing.JButton duplicateButton;
    private javax.swing.JButton upButton;
    // End of variables declaration//GEN-END:variables
}
