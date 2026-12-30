package io.github.chris2011.netbeans.plugins.android.layout;

import io.github.chris2011.netbeans.plugins.android.preview.Preview;
import io.github.chris2011.netbeans.plugins.android.preview.Preview.Screen;
import java.awt.event.ActionEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;
import javax.swing.AbstractAction;
import javax.swing.DefaultCellEditor;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;

/** The design of a layout: palette, attributes and the drawn picture (Matisse form). */
public final class DesignPanel extends JPanel {

    private final transient AttributesModel attributesModel = new AttributesModel(this::setAttribute);
    private transient DesignListener listener;

    public DesignPanel() {
        initComponents();
        deviceBox.setModel(new DefaultComboBoxModel<>(Device.values()));
        zoomBox.setModel(new DefaultComboBoxModel<>(Zoom.values()));
        palette.setListData(PaletteItem.values());
        palette.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        attributes.setModel(attributesModel);
        JComboBox<String> names = new JComboBox<>(AttributesModel.COMMON);
        names.setEditable(true);
        attributes.getColumnModel().getColumn(0).setCellEditor(new DefaultCellEditor(names));
        attributes.putClientProperty("terminateEditOnFocusLost", Boolean.TRUE);
        installButton.setVisible(false);
    }

    private void setAttribute(String name, String value) {
        listener.setAttribute(name, value);
    }

    void setListener(DesignListener newListener) {
        listener = newListener;
        deviceBox.addActionListener(event -> listener.redraw());
        landscapeButton.addActionListener(event -> listener.redraw());
        nightButton.addActionListener(event -> listener.redraw());
        zoomBox.addActionListener(event -> canvas.setZoom((Zoom) zoomBox.getSelectedItem()));
        librariesButton.addActionListener(event -> listener.loadLibraries());
        installButton.addActionListener(event -> listener.install());
        canvas.onClick(listener::select);
        onKey(canvas, "DELETE", listener::deleteSelected);
        onKey(palette, "ENTER", this::insertChosen);
        palette.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent event) {
                if (event.getClickCount() == 2) {
                    insertChosen();
                }
            }
        });
        palette.setDragEnabled(true);
        palette.setTransferHandler(PaletteTransfer.from(palette));
        canvas.setTransferHandler(PaletteTransfer.into((item, place) -> listener.insert(item, canvas.elementAt(place))));
    }

    private static void onKey(JComponent component, String key, Runnable work) {
        component.getInputMap().put(KeyStroke.getKeyStroke(key), key);
        component.getActionMap().put(key, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent event) {
                work.run();
            }
        });
    }

    private void insertChosen() {
        if (palette.getSelectedValue() != null) {
            listener.insert(palette.getSelectedValue(), -1);
        }
    }

    Screen screen() {
        return ((Device) deviceBox.getSelectedItem()).screen(landscapeButton.isSelected(), nightButton.isSelected());
    }

    void showPreview(Preview preview) {
        canvas.show(preview);
        showState(preview.messages());
    }

    /** @param messages the first one is visible, all of them in the tooltip */
    void showState(List<String> messages) {
        stateField.setText(messages.isEmpty() ? "" : messages.get(0).lines().findFirst().orElse(""));
        stateField.setCaretPosition(0);
        stateField.setToolTipText(messages.isEmpty() ? null : String.join("\n", messages));
    }

    void showSelected(LayoutXml.Element element) {
        canvas.select(element == null ? -1 : element.number);
        attributesModel.show(element);
    }

    void setInstallVisible(boolean visible) {
        installButton.setVisible(visible);
    }

    void setBusy(boolean busy) {
        installButton.setEnabled(!busy);
        librariesButton.setEnabled(!busy);
    }

    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {
        java.awt.GridBagConstraints gridBagConstraints;

        deviceBox = new javax.swing.JComboBox<>();
        landscapeButton = new javax.swing.JToggleButton();
        nightButton = new javax.swing.JToggleButton();
        zoomBox = new javax.swing.JComboBox<>();
        librariesButton = new javax.swing.JButton();
        mainSplit = new javax.swing.JSplitPane();
        sideSplit = new javax.swing.JSplitPane();
        paletteScroll = new javax.swing.JScrollPane();
        palette = new javax.swing.JList<>();
        attributesScroll = new javax.swing.JScrollPane();
        attributes = new javax.swing.JTable();
        canvasScroll = new javax.swing.JScrollPane();
        canvas = new io.github.chris2011.netbeans.plugins.android.layout.LayoutCanvas();
        stateField = new javax.swing.JTextField();
        installButton = new javax.swing.JButton();

        setLayout(new java.awt.GridBagLayout());

        deviceBox.setToolTipText(org.openide.util.NbBundle.getMessage(DesignPanel.class, "DesignPanel.deviceBox.toolTipText")); // NOI18N
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 0;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        gridBagConstraints.insets = new java.awt.Insets(4, 4, 4, 4);
        add(deviceBox, gridBagConstraints);

        org.openide.awt.Mnemonics.setLocalizedText(landscapeButton, org.openide.util.NbBundle.getMessage(DesignPanel.class, "DesignPanel.landscapeButton.text")); // NOI18N
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 1;
        gridBagConstraints.gridy = 0;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        gridBagConstraints.insets = new java.awt.Insets(4, 0, 4, 4);
        add(landscapeButton, gridBagConstraints);

        org.openide.awt.Mnemonics.setLocalizedText(nightButton, org.openide.util.NbBundle.getMessage(DesignPanel.class, "DesignPanel.nightButton.text")); // NOI18N
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 2;
        gridBagConstraints.gridy = 0;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        gridBagConstraints.insets = new java.awt.Insets(4, 0, 4, 4);
        add(nightButton, gridBagConstraints);

        zoomBox.setToolTipText(org.openide.util.NbBundle.getMessage(DesignPanel.class, "DesignPanel.zoomBox.toolTipText")); // NOI18N
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 3;
        gridBagConstraints.gridy = 0;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        gridBagConstraints.insets = new java.awt.Insets(4, 0, 4, 4);
        add(zoomBox, gridBagConstraints);

        org.openide.awt.Mnemonics.setLocalizedText(librariesButton, org.openide.util.NbBundle.getMessage(DesignPanel.class, "DesignPanel.librariesButton.text")); // NOI18N
        librariesButton.setToolTipText(org.openide.util.NbBundle.getMessage(DesignPanel.class, "DesignPanel.librariesButton.toolTipText")); // NOI18N
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 4;
        gridBagConstraints.gridy = 0;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        gridBagConstraints.weightx = 1.0;
        gridBagConstraints.insets = new java.awt.Insets(4, 0, 4, 4);
        add(librariesButton, gridBagConstraints);

        mainSplit.setDividerLocation(220);
        sideSplit.setDividerLocation(220);
        sideSplit.setOrientation(javax.swing.JSplitPane.VERTICAL_SPLIT);
        palette.setToolTipText(org.openide.util.NbBundle.getMessage(DesignPanel.class, "DesignPanel.palette.toolTipText")); // NOI18N
        paletteScroll.setViewportView(palette);
        sideSplit.setTopComponent(paletteScroll);

        attributes.setFillsViewportHeight(true);
        attributesScroll.setViewportView(attributes);
        sideSplit.setBottomComponent(attributesScroll);
        mainSplit.setLeftComponent(sideSplit);

        canvasScroll.setViewportView(canvas);
        mainSplit.setRightComponent(canvasScroll);
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 1;
        gridBagConstraints.gridwidth = 5;
        gridBagConstraints.fill = java.awt.GridBagConstraints.BOTH;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        gridBagConstraints.weightx = 1.0;
        gridBagConstraints.weighty = 1.0;
        add(mainSplit, gridBagConstraints);

        stateField.setColumns(10);
        stateField.setEditable(false);
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 2;
        gridBagConstraints.gridwidth = 5;
        gridBagConstraints.fill = java.awt.GridBagConstraints.HORIZONTAL;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        gridBagConstraints.weightx = 1.0;
        gridBagConstraints.insets = new java.awt.Insets(4, 4, 4, 4);
        add(stateField, gridBagConstraints);

        org.openide.awt.Mnemonics.setLocalizedText(installButton, org.openide.util.NbBundle.getMessage(DesignPanel.class, "DesignPanel.installButton.text")); // NOI18N
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 3;
        gridBagConstraints.gridwidth = 5;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        gridBagConstraints.insets = new java.awt.Insets(0, 4, 4, 4);
        add(installButton, gridBagConstraints);
    }// </editor-fold>//GEN-END:initComponents

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JTable attributes;
    private javax.swing.JScrollPane attributesScroll;
    private io.github.chris2011.netbeans.plugins.android.layout.LayoutCanvas canvas;
    private javax.swing.JScrollPane canvasScroll;
    private javax.swing.JComboBox<io.github.chris2011.netbeans.plugins.android.layout.Device> deviceBox;
    private javax.swing.JButton installButton;
    private javax.swing.JToggleButton landscapeButton;
    private javax.swing.JButton librariesButton;
    private javax.swing.JSplitPane mainSplit;
    private javax.swing.JToggleButton nightButton;
    private javax.swing.JList<io.github.chris2011.netbeans.plugins.android.layout.PaletteItem> palette;
    private javax.swing.JScrollPane paletteScroll;
    private javax.swing.JSplitPane sideSplit;
    private javax.swing.JTextField stateField;
    private javax.swing.JComboBox<io.github.chris2011.netbeans.plugins.android.layout.Zoom> zoomBox;
    // End of variables declaration//GEN-END:variables
}
