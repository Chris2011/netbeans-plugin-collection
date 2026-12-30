package io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.designer;

import io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.designer.DesignerProcess.Picture;

/** The picture of a form and below it what is selected or wrong. */
public class DesignerPanel extends javax.swing.JPanel {

    public DesignerPanel() {
        initComponents();
    }

    DesignCanvas canvas() {
        return canvas;
    }

    void showPicture(Picture picture) {
        canvas.show(picture);
        showMessage(" ");
    }

    /** The last picture stays. */
    void showMessage(String text) {
        status.setText(text.lines().findFirst().orElse(" "));
        status.setToolTipText(text.isBlank() ? null : text);
    }

    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {
        scroll = new javax.swing.JScrollPane();
        canvas = new io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.designer.DesignCanvas();
        status = new javax.swing.JLabel();

        setLayout(new java.awt.BorderLayout());

        scroll.setViewportView(canvas);

        add(scroll, java.awt.BorderLayout.CENTER);

        status.setText(" ");
        status.setBorder(javax.swing.BorderFactory.createEmptyBorder(4, 6, 4, 6));
        add(status, java.awt.BorderLayout.SOUTH);
    }// </editor-fold>//GEN-END:initComponents

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.designer.DesignCanvas canvas;
    private javax.swing.JScrollPane scroll;
    private javax.swing.JLabel status;
    // End of variables declaration//GEN-END:variables
}
