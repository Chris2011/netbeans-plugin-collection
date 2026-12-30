package io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.nuget;

import java.awt.Component;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JList;
import org.openide.util.ImageUtilities;

/** Name and version, below it what the package is. */
final class PackageRenderer extends DefaultListCellRenderer {

    private static final String ICON = "io/github/chris2011/netbeans/plugins/dotnetcore4netbeans/package.svg";
    private static final int MAX = 110;

    @Override
    public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean selected, boolean focus) {
        super.getListCellRendererComponent(list, value, index, selected, focus);
        if (value instanceof NuGetPackage p) {
            setText(html(p));
            setIcon(ImageUtilities.loadImageIcon(ICON, false));
            setBorder(javax.swing.BorderFactory.createEmptyBorder(3, 4, 3, 4));
        }
        return this;
    }

    static String html(NuGetPackage p) {
        String version = p.installed() == null ? p.latest() : p.latest() == null ? p.installed()
                : p.installed() + " \u2192 " + p.latest();
        String text = p.description().strip().replaceAll("\\s+", " ");
        text = text.length() > MAX ? text.substring(0, MAX) + "\u2026" : text;
        return "<html><b>" + escape(p.id()) + "</b>&nbsp; " + escape(version == null ? "" : version)
                + (text.isEmpty() ? "" : "<br>" + escape(text));
    }

    /** The texts come from the package sources. */
    static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
