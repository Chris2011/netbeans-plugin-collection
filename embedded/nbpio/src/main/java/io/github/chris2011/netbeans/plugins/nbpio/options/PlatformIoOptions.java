package io.github.chris2011.netbeans.plugins.nbpio.options;

import io.github.chris2011.netbeans.common.ui.options.AbstractOptionsPanelController;
import io.github.chris2011.netbeans.common.ui.options.OptionsPanel;
import org.netbeans.spi.options.OptionsPanelController;
import org.openide.util.NbBundle.Messages;

/** Tools > Options > PlatformIO. */
@OptionsPanelController.TopLevelRegistration(id = PlatformIoOptions.ID, categoryName = "#CTL_PlatformIO",
        iconBase = "io/github/chris2011/netbeans/plugins/nbpio/nbpio.png", keywords = "#KW_PlatformIO",
        keywordsCategory = PlatformIoOptions.ID)
@Messages({"CTL_PlatformIO=PlatformIO", "KW_PlatformIO=platformio, pio, arduino, esp32, embedded, board, cli"})
public final class PlatformIoOptions extends AbstractOptionsPanelController {

    public static final String ID = "PlatformIO";

    @Override
    protected OptionsPanel createPanel() {
        return new CliOptionsPanel(this::changed);
    }
}
