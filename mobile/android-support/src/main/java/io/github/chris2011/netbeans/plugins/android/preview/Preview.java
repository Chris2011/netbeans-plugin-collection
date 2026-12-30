package io.github.chris2011.netbeans.plugins.android.preview;

import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.List;

/**
 * A drawn layout.
 *
 * @param image null when the layout cannot be drawn; the messages say why
 * @param views a view before those in it
 */
public record Preview(BufferedImage image, List<View> views, List<String> messages) {

    /** @param element number of the element in the file, the first one is 0 */
    public record View(int element, Rectangle bounds) {
    }

    /**
     * @param theme name without "@style/", with "android:" before it for one of the system
     * @param libraries list of ProjectLibraries, "" without
     */
    public record Request(String xml, String theme, Screen screen, String libraries, List<String> resFolders) {
    }

    /** Sizes in pixels, density in dpi. */
    public record Screen(int width, int height, int density, boolean night) {
    }
}
