package io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.nuget;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.swing.table.AbstractTableModel;
import org.openide.filesystems.FileObject;
import org.openide.util.NbBundle;

/** The projects with a check box and the version each one has of the chosen package. */
final class ProjectsTableModel extends AbstractTableModel {

    private final List<FileObject> projects = new ArrayList<>();
    private final List<Boolean> checked = new ArrayList<>();
    private Map<FileObject, String> versions = Map.of();

    void setProjects(List<FileObject> files) {
        projects.clear();
        projects.addAll(files);
        checked.clear();
        files.forEach(f -> checked.add(files.size() == 1));
        fireTableDataChanged();
    }

    /** @param versions the version of the package, for the projects that have it */
    void setVersions(Map<FileObject, String> versions) {
        this.versions = versions;
        for (int i = 0; i < projects.size(); i++) {
            checked.set(i, projects.size() == 1 || versions.containsKey(projects.get(i)));
        }
        fireTableDataChanged();
    }

    List<FileObject> checked() {
        List<FileObject> result = new ArrayList<>();
        for (int i = 0; i < projects.size(); i++) {
            if (checked.get(i)) {
                result.add(projects.get(i));
            }
        }
        return result;
    }

    boolean has(FileObject project) {
        return versions.containsKey(project);
    }

    @Override
    public int getRowCount() {
        return projects.size();
    }

    @Override
    public int getColumnCount() {
        return 3;
    }

    @Override
    public String getColumnName(int column) {
        return column == 0 ? "" : NbBundle.getMessage(ProjectsTableModel.class, "ProjectsTableModel.column" + column);
    }

    @Override
    public Class<?> getColumnClass(int column) {
        return column == 0 ? Boolean.class : String.class;
    }

    @Override
    public boolean isCellEditable(int row, int column) {
        return column == 0;
    }

    @Override
    public Object getValueAt(int row, int column) {
        FileObject project = projects.get(row);
        return switch (column) {
            case 0 -> checked.get(row);
            case 1 -> project.getName();
            default -> versions.getOrDefault(project, "");
        };
    }

    @Override
    public void setValueAt(Object value, int row, int column) {
        checked.set(row, Boolean.TRUE.equals(value));
        fireTableCellUpdated(row, column);
    }
}
