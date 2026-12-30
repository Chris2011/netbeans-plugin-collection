package io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.notebook;

import java.awt.event.ActionEvent;
import java.util.Locale;
import java.util.function.Consumer;
import javax.swing.AbstractAction;
import javax.swing.Action;
import javax.swing.ActionMap;
import javax.swing.InputMap;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.KeyStroke;
import org.openide.util.ImageUtilities;
import org.openide.util.NbBundle;

/** What buttons and keys do with the selected cell. Names, icons and keys are those of Jupyter. */
enum Command {
    RUN("control ENTER", true), RUN_AND_NEXT("shift ENTER", true), RUN_AND_INSERT("alt ENTER", true),
    SELECT("ESCAPE", true), EDIT("ENTER", false),
    PREVIOUS("UP", false), NEXT("DOWN", false),
    ABOVE("A", false), BELOW("B", false), CUT("X", false), COPY("C", false), PASTE("V", false),
    DELETE("DELETE", false), DUPLICATE(null, false), UP("control shift UP", false), DOWN("control shift DOWN", false),
    CODE("Y", false), MARKDOWN("M", false), RAW("R", false);

    private final KeyStroke key;
    private final boolean whileEditing;

    Command(String key, boolean whileEditing) {
        this.key = KeyStroke.getKeyStroke(key);
        this.whileEditing = whileEditing;
    }

    /** The keys of a selected cell, or of its editor. */
    static void bind(JComponent component, boolean editing, Consumer<Command> target) {
        InputMap keys = component.getInputMap();
        ActionMap actions = component.getActionMap();
        for (Command command : values()) {
            if (command.key != null && (command.whileEditing || !editing)) {
                keys.put(command.key, command);
                actions.put(command, command.action(target));
            }
        }
    }

    private Action action(Consumer<Command> target) {
        return new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent event) {
                target.accept(Command.this);
            }
        };
    }

    /** @param icon also the key of its text in the bundle */
    static void decorate(JButton button, String icon, Runnable action) {
        String text = NbBundle.getMessage(Command.class, "Command." + icon);
        button.setIcon(ImageUtilities.loadImageIcon(
                "io/github/chris2011/netbeans/plugins/dotnetcore4netbeans/notebook/icons/" + icon + ".svg", false)); // NOI18N
        button.setToolTipText(text);
        button.getAccessibleContext().setAccessibleName(text);
        button.setFocusable(false); // the cell stays the active one
        button.addActionListener(e -> action.run());
    }

    void decorate(JButton button, Consumer<Command> target) {
        decorate(button, name().toLowerCase(Locale.ROOT), () -> target.accept(this));
    }
}
