package io.github.chris2011.netbeans.common.ui.options;

import javax.swing.JComponent;

/**
 * Interface for options panels used with {@link AbstractOptionsPanelController}.
 */
public interface OptionsPanel {

    /**
     * Load settings from storage.
     */
    void load();

    /**
     * Store settings to storage.
     */
    void store();

    /**
     * Check if the current settings are valid.
     * @return true if settings are valid, false otherwise
     */
    boolean valid();

    /**
     * Get the JComponent for this panel.
     * @return the UI component
     */
    JComponent asJComponent();
}
