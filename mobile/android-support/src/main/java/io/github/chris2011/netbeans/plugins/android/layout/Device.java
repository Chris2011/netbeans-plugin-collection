package io.github.chris2011.netbeans.plugins.android.layout;

import io.github.chris2011.netbeans.plugins.android.preview.Preview.Screen;
import org.openide.util.NbBundle.Messages;

/** Screens to draw a layout for. */
@Messages({"LBL_PHONE=Phone", "LBL_SMALL_PHONE=Small Phone", "LBL_FOLDABLE=Foldable", "LBL_TABLET=Tablet"})
enum Device {
    PHONE(1080, 2400, 420, Bundle.LBL_PHONE()),
    SMALL_PHONE(720, 1280, 320, Bundle.LBL_SMALL_PHONE()),
    FOLDABLE(1840, 2208, 420, Bundle.LBL_FOLDABLE()),
    TABLET(1600, 2560, 320, Bundle.LBL_TABLET());

    private final int width;
    private final int height;
    private final int density;
    private final String label;

    Device(int width, int height, int density, String label) {
        this.width = width;
        this.height = height;
        this.density = density;
        this.label = label;
    }

    Screen screen(boolean landscape, boolean night) {
        return new Screen(landscape ? height : width, landscape ? width : height, density, night);
    }

    @Override
    public String toString() {
        return label;
    }
}
