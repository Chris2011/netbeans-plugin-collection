package io.github.chris2011.netbeans.plugins.android.layout;

import java.awt.Point;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.StringSelection;
import java.awt.datatransfer.Transferable;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.io.IOException;
import java.util.function.BiConsumer;
import javax.swing.JComponent;
import javax.swing.JList;
import javax.swing.TransferHandler;

/** Drags a view from the palette into the picture. */
final class PaletteTransfer {

    private PaletteTransfer() {
    }

    static TransferHandler from(JList<PaletteItem> palette) {
        return new TransferHandler() {
            @Override
            public int getSourceActions(JComponent component) {
                return COPY;
            }

            @Override
            protected Transferable createTransferable(JComponent component) {
                return palette.getSelectedValue() == null ? null : new StringSelection(palette.getSelectedValue().name());
            }
        };
    }

    /** @param dropped is told the view and the place in the component */
    static TransferHandler into(BiConsumer<PaletteItem, Point> dropped) {
        return new TransferHandler() {
            @Override
            public boolean canImport(TransferSupport support) {
                return support.isDrop() && support.isDataFlavorSupported(DataFlavor.stringFlavor);
            }

            @Override
            public boolean importData(TransferSupport support) {
                try {
                    PaletteItem item = PaletteItem.valueOf((String) support.getTransferable().getTransferData(DataFlavor.stringFlavor));
                    dropped.accept(item, support.getDropLocation().getDropPoint());
                    return true;
                } catch (UnsupportedFlavorException | IOException | IllegalArgumentException ex) {
                    return false; // some other text was dropped
                }
            }
        };
    }
}
