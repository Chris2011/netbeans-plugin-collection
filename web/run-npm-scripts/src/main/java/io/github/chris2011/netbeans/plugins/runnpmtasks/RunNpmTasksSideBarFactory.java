package io.github.chris2011.netbeans.plugins.runnpmtasks;

import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.text.Document;
import javax.swing.text.JTextComponent;
import javax.swing.text.StyledDocument;
import org.netbeans.spi.editor.SideBarFactory;

public class RunNpmTasksSideBarFactory implements SideBarFactory {

    private static final Logger LOG = Logger.getLogger(RunNpmTasksSideBarFactory.class.getName());

    @Override
    public JComponent createSideBar(JTextComponent target) {
        try {
            LOG.log(Level.INFO, "RunNpmTasksSideBarFactory.createSideBar called, target={0}", target);
            Document doc = target.getDocument();
            LOG.log(Level.INFO, "Document type: {0}", doc == null ? "null" : doc.getClass().getName());

            if (doc == null) {
                LOG.log(Level.WARNING, "Document is null, returning empty panel");
                return new JPanel();
            }
            if (!(doc instanceof StyledDocument)) {
                LOG.log(Level.WARNING, "Document is not a StyledDocument but {0}, returning empty panel", doc.getClass().getName());
                return new JPanel();
            }

            StyledDocument styledDoc = (StyledDocument) doc;
            LOG.log(Level.INFO, "Creating RunNpmTasksSideBarPanel");
            return new RunNpmTasksSideBarPanel(target, new PackageJsonProcessor(styledDoc));
        } catch (Exception ex) {
            LOG.log(Level.SEVERE, "RunNpmTasksSideBarFactory.createSideBar failed", ex);
            return new JPanel();
        }
    }
}
