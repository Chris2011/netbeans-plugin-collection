package io.github.chris2011.netbeans.plugins.android.layout;

import java.util.List;
import java.util.function.BiConsumer;
import javax.swing.table.AbstractTableModel;
import org.openide.util.NbBundle.Messages;

/** Attributes of the selected view; the last row takes a new one. */
@Messages({"COL_Attribute=Attribute", "COL_Value=Value"})
final class AttributesModel extends AbstractTableModel {

    static final String[] COMMON = {"android:id", "android:text", "android:hint", "android:background", "android:gravity",
        "android:layout_gravity", "android:layout_weight", "android:layout_margin", "android:layout_marginTop", "android:layout_marginStart",
        "android:layout_marginEnd", "android:layout_marginBottom", "android:padding", "android:textSize", "android:textColor", "android:textStyle",
        "android:visibility", "android:enabled", "android:src", "android:contentDescription", "android:inputType", "android:onClick", "style",
        "app:layout_constraintTop_toTopOf", "app:layout_constraintTop_toBottomOf", "app:layout_constraintBottom_toBottomOf",
        "app:layout_constraintStart_toStartOf", "app:layout_constraintEnd_toEndOf"};

    private final BiConsumer<String, String> change;
    private List<LayoutXml.Attribute> attributes = List.of();
    private boolean selected;
    private String newName = "";

    /** @param change is told the name and the new value, "" to remove the attribute */
    AttributesModel(BiConsumer<String, String> change) {
        this.change = change;
    }

    void show(LayoutXml.Element element) {
        List<LayoutXml.Attribute> next = element == null ? List.of() : element.attributes;
        boolean same = names(next).equals(names(attributes)) && selected == (element != null);
        attributes = next;
        selected = element != null;
        if (same) {
            fireTableRowsUpdated(0, Math.max(getRowCount() - 1, 0)); // keeps the selected row
        } else {
            newName = "";
            fireTableDataChanged();
        }
    }

    private static List<String> names(List<LayoutXml.Attribute> attributes) {
        return attributes.stream().map(LayoutXml.Attribute::name).toList();
    }

    @Override
    public int getRowCount() {
        return selected ? attributes.size() + 1 : 0;
    }

    @Override
    public int getColumnCount() {
        return 2;
    }

    @Override
    public String getColumnName(int column) {
        return column == 0 ? Bundle.COL_Attribute() : Bundle.COL_Value();
    }

    @Override
    public boolean isCellEditable(int row, int column) {
        return column == 1 || row == attributes.size();
    }

    @Override
    public Object getValueAt(int row, int column) {
        if (row >= attributes.size()) {
            return column == 0 ? newName : "";
        }
        return column == 0 ? attributes.get(row).name() : attributes.get(row).value();
    }

    @Override
    public void setValueAt(Object value, int row, int column) {
        String text = value.toString().strip();
        if (column == 0) {
            newName = text.isEmpty() || text.contains(":") || text.equals("style") ? text : "android:" + text;
        } else if (row < attributes.size()) {
            if (!text.equals(attributes.get(row).value())) {
                change.accept(attributes.get(row).name(), text);
            }
        } else if (newName.matches("[\\w.-]+(:[\\w.-]+)?") && !text.isEmpty()) {
            change.accept(newName, text);
        }
    }
}
