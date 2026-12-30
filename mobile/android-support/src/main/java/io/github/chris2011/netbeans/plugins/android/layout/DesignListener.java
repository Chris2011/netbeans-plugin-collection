package io.github.chris2011.netbeans.plugins.android.layout;

/** What the user does in the design. Elements are numbers in the file, -1 as target is the selected one. */
interface DesignListener {

    void redraw();

    void select(int element);

    void insert(PaletteItem item, int target);

    void deleteSelected();

    void setAttribute(String name, String value);

    void install();

    void loadLibraries();
}
