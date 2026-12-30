package io.github.chris2011.netbeans.plugins.android.layout;

import org.openide.util.NbBundle.Messages;

/** Size of the drawn layout. */
@Messages("LBL_FIT=Fit")
enum Zoom {
    FIT(0), P25(25), P50(50), P75(75), P100(100);

    final int percent;

    Zoom(int percent) {
        this.percent = percent;
    }

    @Override
    public String toString() {
        return this == FIT ? Bundle.LBL_FIT() : percent + " %";
    }
}
