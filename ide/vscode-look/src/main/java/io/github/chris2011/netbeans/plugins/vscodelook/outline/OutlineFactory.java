package io.github.chris2011.netbeans.plugins.vscodelook.outline;

import io.github.chris2011.netbeans.common.outline.EditorOutline;
import io.github.chris2011.netbeans.plugins.vscodelook.focus.EditorSticky;
import io.github.chris2011.netbeans.plugins.vscodelook.settings.Settings;
import io.github.chris2011.netbeans.plugins.vscodelook.theme.LookRefresh;
import javax.swing.JComponent;
import javax.swing.text.JTextComponent;
import org.netbeans.spi.editor.SideBarFactory;

/** Puts the outline beside all editors; registered in the layer. Switched with View › Appearance › Editor Outline and the options. */
public final class OutlineFactory implements SideBarFactory {

    @Override
    public JComponent createSideBar(JTextComponent editor) {
        EditorSticky.attach(editor); // for the same editors
        EditorOutline outline = new EditorOutline(editor, Settings.prefs());
        LookRefresh.with(outline, outline::readAgain); // another theme
        return outline;
    }
}
