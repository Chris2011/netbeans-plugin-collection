package io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.nuget;

import java.awt.event.ActionListener;
import java.io.File;
import java.text.NumberFormat;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.DefaultListModel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import org.openide.filesystems.FileObject;
import org.openide.filesystems.FileUtil;
import org.openide.util.NbBundle;
import org.openide.util.RequestProcessor;

/** Browse, installed packages and updates for one project or all of a solution. The .NET CLI does the work. */
public class PackageManagerPanel extends javax.swing.JPanel {

    private static final Logger LOG = Logger.getLogger(PackageManagerPanel.class.getName());
    private static final RequestProcessor RP = new RequestProcessor(PackageManagerPanel.class.getName(), 3);

    private final DefaultListModel<NuGetPackage> packages = new DefaultListModel<>();
    private final ProjectsTableModel table = new ProjectsTableModel();
    private final Timer typing = new Timer(500, e -> load());
    private List<FileObject> projects = List.of();
    private File folder;
    private int listRequest; // an answer counts only when it is the last one asked for
    private int versionRequest;
    private boolean working;

    public PackageManagerPanel() {
        initComponents();
        typing.setRepeats(false);
        list.setModel(packages);
        list.setCellRenderer(new PackageRenderer());
        projectTable.setModel(table);
        projectTable.getColumnModel().getColumn(0).setMaxWidth(40);
        ActionListener reload = e -> load();
        browse.addActionListener(reload);
        installed.addActionListener(reload);
        updates.addActionListener(reload);
        prerelease.addActionListener(reload);
        search.addActionListener(reload);
        search.getDocument().addDocumentListener(new DocumentChange(typing::restart));
        list.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                showPackage();
            }
        });
        table.addTableModelListener(e -> enableButtons());
        install.addActionListener(e -> install());
        uninstall.addActionListener(e -> uninstall());
        updateAll.addActionListener(e -> updateAll());
        showPackage();
    }

    /** @param files the project files to manage, not empty */
    void setProjects(List<FileObject> files) {
        projects = List.copyOf(files);
        folder = FileUtil.toFile(files.get(0).getParent());
        table.setProjects(projects);
        load();
    }

    private void load() {
        typing.stop();
        if (projects.isEmpty()) {
            return;
        }
        int request = ++listRequest;
        String text = search.getText().strip();
        boolean pre = prerelease.isSelected();
        List<FileObject> files = projects;
        status.setText(message(updates.isSelected() ? "checking" : "searching"));
        Supplier<List<NuGetPackage>> job = browse.isSelected() ? () -> NuGetCli.search(folder, text, pre)
                : updates.isSelected() ? () -> NuGetCli.merge(files, p -> NuGetCli.outdated(p, pre), text)
                : () -> NuGetCli.merge(files, NuGetCli::installed, text);
        ask(job, () -> request == listRequest, this::showPackages);
    }

    /** Runs {@code job} in the background and gives the answer to {@code show} on the event thread. */
    private <T> void ask(Supplier<T> job, java.util.function.BooleanSupplier wanted, Consumer<T> show) {
        RP.post(() -> {
            try {
                T answer = job.get();
                SwingUtilities.invokeLater(() -> {
                    if (wanted.getAsBoolean()) {
                        show.accept(answer);
                    }
                });
            } catch (IllegalStateException ex) { // no network, an old SDK, a broken project
                LOG.log(Level.INFO, null, ex);
                SwingUtilities.invokeLater(() -> {
                    if (wanted.getAsBoolean()) {
                        packages.clear();
                        status.setText(ex.getMessage().lines().findFirst().orElse(""));
                        status.setToolTipText(ex.getMessage());
                    }
                });
            }
        });
    }

    private void showPackages(List<NuGetPackage> found) {
        String chosen = list.getSelectedValue() == null ? null : list.getSelectedValue().id();
        packages.clear();
        packages.addAll(found);
        status.setToolTipText(null);
        status.setText(found.isEmpty() ? message("nothing") : message("count", found.size()));
        for (int i = 0; i < found.size(); i++) {
            if (found.get(i).id().equals(chosen)) {
                list.setSelectedIndex(i);
            }
        }
        if (list.isSelectionEmpty() && !found.isEmpty()) {
            list.setSelectedIndex(0);
        }
        updateAll.setVisible(updates.isSelected());
        enableButtons();
    }

    private void showPackage() {
        NuGetPackage p = list.getSelectedValue();
        int request = ++versionRequest;
        packageName.setText(p == null ? " " : p.id());
        description.setText(p == null ? "" : p.description());
        facts.setText(p == null || p.owners().isEmpty() ? " "
                : message("facts", p.owners(), NumberFormat.getIntegerInstance().format(p.downloads())));
        version.removeAllItems();
        table.setVersions(Map.of());
        enableButtons();
        if (p == null) {
            return;
        }
        if (p.latest() != null) {
            version.addItem(p.latest());
        }
        boolean pre = prerelease.isSelected();
        List<FileObject> files = projects;
        ask(() -> NuGetCli.versionsIn(files, p.id()), () -> request == versionRequest, table::setVersions);
        ask(() -> NuGetCli.versions(folder, p.id(), pre), () -> request == versionRequest, versions -> {
            version.removeAllItems();
            versions.forEach(version::addItem);
            enableButtons();
        });
    }

    private void enableButtons() {
        List<FileObject> checked = table.checked();
        boolean there = checked.stream().anyMatch(table::has);
        install.setText(message(there ? "update" : "install.text"));
        install.setEnabled(!working && !checked.isEmpty() && version.getSelectedItem() != null);
        uninstall.setEnabled(!working && there && !list.isSelectionEmpty());
        updateAll.setEnabled(!working && !packages.isEmpty());
    }

    private void install() {
        String id = list.getSelectedValue().id();
        String chosen = version.getSelectedItem().toString();
        List<FileObject> files = table.checked();
        run(() -> files.stream().map(p -> PackageChange.add(p, id, chosen)).toList());
    }

    private void uninstall() {
        String id = list.getSelectedValue().id();
        List<FileObject> files = table.checked().stream().filter(table::has).toList();
        run(() -> files.stream().map(p -> PackageChange.remove(p, id)).toList());
    }

    private void updateAll() {
        List<NuGetPackage> newer = Collections.list(packages.elements());
        List<FileObject> files = projects;
        run(() -> PackageChange.updates(files, newer));
    }

    private void run(Supplier<List<PackageChange>> changes) {
        working = true;
        enableButtons();
        status.setText(message("working"));
        RP.post(() -> {
            boolean ok = PackageChange.run(changes.get());
            SwingUtilities.invokeLater(() -> {
                working = false;
                if (ok) {
                    load();
                } else {
                    status.setText(message("failed"));
                }
                showPackage();
            });
        });
    }

    private static String message(String key, Object... arguments) {
        return NbBundle.getMessage(PackageManagerPanel.class, "PackageManagerPanel." + key, arguments);
    }

    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {
        java.awt.GridBagConstraints gridBagConstraints;

        modes = new javax.swing.ButtonGroup();
        top = new javax.swing.JPanel();
        modesPanel = new javax.swing.JPanel();
        browse = new javax.swing.JToggleButton();
        installed = new javax.swing.JToggleButton();
        updates = new javax.swing.JToggleButton();
        search = new javax.swing.JTextField();
        prerelease = new javax.swing.JCheckBox();
        split = new javax.swing.JSplitPane();
        listScroll = new javax.swing.JScrollPane();
        list = new javax.swing.JList<>();
        details = new javax.swing.JPanel();
        packageName = new javax.swing.JLabel();
        facts = new javax.swing.JLabel();
        descriptionScroll = new javax.swing.JScrollPane();
        description = new javax.swing.JTextArea();
        versionLabel = new javax.swing.JLabel();
        version = new javax.swing.JComboBox<>();
        tableScroll = new javax.swing.JScrollPane();
        projectTable = new javax.swing.JTable();
        buttons = new javax.swing.JPanel();
        install = new javax.swing.JButton();
        uninstall = new javax.swing.JButton();
        updateAll = new javax.swing.JButton();
        status = new javax.swing.JLabel();

        setBorder(javax.swing.BorderFactory.createEmptyBorder(6, 6, 6, 6));
        setLayout(new java.awt.BorderLayout());

        top.setLayout(new java.awt.BorderLayout());

        modesPanel.setLayout(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT));

        modes.add(browse);
        browse.setSelected(true);
        browse.setText(org.openide.util.NbBundle.getMessage(PackageManagerPanel.class, "PackageManagerPanel.browse.text"));
        modesPanel.add(browse);

        modes.add(installed);
        installed.setText(org.openide.util.NbBundle.getMessage(PackageManagerPanel.class, "PackageManagerPanel.installed.text"));
        modesPanel.add(installed);

        modes.add(updates);
        updates.setText(org.openide.util.NbBundle.getMessage(PackageManagerPanel.class, "PackageManagerPanel.updates.text"));
        modesPanel.add(updates);

        top.add(modesPanel, java.awt.BorderLayout.LINE_START);

        search.setToolTipText(org.openide.util.NbBundle.getMessage(PackageManagerPanel.class, "PackageManagerPanel.search.tooltip"));
        top.add(search, java.awt.BorderLayout.CENTER);

        prerelease.setText(org.openide.util.NbBundle.getMessage(PackageManagerPanel.class, "PackageManagerPanel.prerelease.text"));
        top.add(prerelease, java.awt.BorderLayout.LINE_END);

        add(top, java.awt.BorderLayout.NORTH);

        split.setResizeWeight(0.55);
        list.setSelectionMode(javax.swing.ListSelectionModel.SINGLE_SELECTION);
        listScroll.setViewportView(list);

        split.setLeftComponent(listScroll);

        details.setBorder(javax.swing.BorderFactory.createEmptyBorder(6, 10, 6, 6));
        details.setLayout(new java.awt.GridBagLayout());

        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 0;
        gridBagConstraints.gridwidth = 3;
        gridBagConstraints.fill = java.awt.GridBagConstraints.HORIZONTAL;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        gridBagConstraints.insets = new java.awt.Insets(0, 0, 4, 0);
        details.add(packageName, gridBagConstraints);

        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 1;
        gridBagConstraints.gridwidth = 3;
        gridBagConstraints.fill = java.awt.GridBagConstraints.HORIZONTAL;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        gridBagConstraints.insets = new java.awt.Insets(0, 0, 6, 0);
        details.add(facts, gridBagConstraints);

        description.setEditable(false);
        description.setColumns(20);
        description.setLineWrap(true);
        description.setRows(4);
        description.setWrapStyleWord(true);
        descriptionScroll.setViewportView(description);

        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 2;
        gridBagConstraints.gridwidth = 3;
        gridBagConstraints.fill = java.awt.GridBagConstraints.BOTH;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        gridBagConstraints.weightx = 1.0;
        gridBagConstraints.weighty = 1.0;
        gridBagConstraints.insets = new java.awt.Insets(0, 0, 8, 0);
        details.add(descriptionScroll, gridBagConstraints);

        versionLabel.setLabelFor(version);
        versionLabel.setText(org.openide.util.NbBundle.getMessage(PackageManagerPanel.class, "PackageManagerPanel.versionLabel.text"));
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 3;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        gridBagConstraints.insets = new java.awt.Insets(0, 0, 8, 6);
        details.add(versionLabel, gridBagConstraints);

        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 1;
        gridBagConstraints.gridy = 3;
        gridBagConstraints.gridwidth = 2;
        gridBagConstraints.fill = java.awt.GridBagConstraints.HORIZONTAL;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        gridBagConstraints.weightx = 1.0;
        gridBagConstraints.insets = new java.awt.Insets(0, 0, 8, 0);
        details.add(version, gridBagConstraints);

        tableScroll.setViewportView(projectTable);

        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 4;
        gridBagConstraints.gridwidth = 3;
        gridBagConstraints.fill = java.awt.GridBagConstraints.BOTH;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        gridBagConstraints.weightx = 1.0;
        gridBagConstraints.weighty = 1.0;
        gridBagConstraints.insets = new java.awt.Insets(0, 0, 8, 0);
        details.add(tableScroll, gridBagConstraints);

        buttons.setLayout(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT));

        install.setText(org.openide.util.NbBundle.getMessage(PackageManagerPanel.class, "PackageManagerPanel.install.text"));
        buttons.add(install);

        uninstall.setText(org.openide.util.NbBundle.getMessage(PackageManagerPanel.class, "PackageManagerPanel.uninstall.text"));
        buttons.add(uninstall);

        updateAll.setText(org.openide.util.NbBundle.getMessage(PackageManagerPanel.class, "PackageManagerPanel.updateAll.text"));
        buttons.add(updateAll);

        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 5;
        gridBagConstraints.gridwidth = 3;
        gridBagConstraints.fill = java.awt.GridBagConstraints.HORIZONTAL;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        details.add(buttons, gridBagConstraints);

        split.setRightComponent(details);

        add(split, java.awt.BorderLayout.CENTER);

        status.setText(" ");
        add(status, java.awt.BorderLayout.SOUTH);
    }// </editor-fold>//GEN-END:initComponents

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JToggleButton browse;
    private javax.swing.JPanel buttons;
    private javax.swing.JTextArea description;
    private javax.swing.JScrollPane descriptionScroll;
    private javax.swing.JPanel details;
    private javax.swing.JLabel facts;
    private javax.swing.JButton install;
    private javax.swing.JToggleButton installed;
    private javax.swing.JList<NuGetPackage> list;
    private javax.swing.JScrollPane listScroll;
    private javax.swing.ButtonGroup modes;
    private javax.swing.JPanel modesPanel;
    private javax.swing.JLabel packageName;
    private javax.swing.JCheckBox prerelease;
    private javax.swing.JTable projectTable;
    private javax.swing.JTextField search;
    private javax.swing.JSplitPane split;
    private javax.swing.JLabel status;
    private javax.swing.JScrollPane tableScroll;
    private javax.swing.JPanel top;
    private javax.swing.JButton uninstall;
    private javax.swing.JButton updateAll;
    private javax.swing.JToggleButton updates;
    private javax.swing.JComboBox<String> version;
    private javax.swing.JLabel versionLabel;
    // End of variables declaration//GEN-END:variables
}
