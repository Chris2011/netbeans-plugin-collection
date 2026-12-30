package io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.filetypes.cs.editor;

import java.util.Collection;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.event.DocumentEvent;
import javax.swing.text.BadLocationException;
import javax.swing.text.Document;
import org.netbeans.api.editor.fold.Fold;
import org.netbeans.api.editor.fold.FoldHierarchy;
import org.netbeans.api.editor.fold.FoldTemplate;
import org.netbeans.api.editor.fold.FoldType;
import org.netbeans.api.editor.mimelookup.MimeRegistration;
import org.netbeans.spi.editor.fold.FoldHierarchyTransaction;
import org.netbeans.spi.editor.fold.FoldInfo;
import org.netbeans.spi.editor.fold.FoldManager;
import org.netbeans.spi.editor.fold.FoldManagerFactory;
import org.netbeans.spi.editor.fold.FoldOperation;
import org.netbeans.spi.editor.fold.FoldTypeProvider;
import org.openide.util.RequestProcessor;

/** Shows the folds of {@link CSharpFolds} in the editor. */
public final class CSharpFoldManager implements FoldManager {

    private static final Logger LOG = Logger.getLogger(CSharpFoldManager.class.getName());
    private static final RequestProcessor RP = new RequestProcessor(CSharpFoldManager.class);
    private static final int DELAY = 300;

    private final RequestProcessor.Task refresh = RP.create(this::refresh);
    private FoldOperation operation;

    @Override
    public void init(FoldOperation operation) {
        this.operation = operation;
    }

    @Override
    public void initFolds(FoldHierarchyTransaction transaction) {
        refresh.schedule(0);
    }

    private void refresh() {
        FoldHierarchy hierarchy = operation.getHierarchy();
        Document document = hierarchy.getComponent().getDocument();
        document.render(() -> { // no edit between finding and showing
            hierarchy.lock();
            try {
                if (!operation.isReleased() && document == hierarchy.getComponent().getDocument()) {
                    String text = document.getText(0, document.getLength());
                    operation.update(CSharpFolds.find(text).stream().map(CSharpFoldManager::info).toList(), null, null);
                }
            } catch (BadLocationException ex) {
                LOG.log(Level.INFO, null, ex);
            } finally {
                hierarchy.unlock();
            }
        });
    }

    private static FoldInfo info(CSharpFolds.Range range) {
        FoldType type = switch (range.kind()) {
            case BLOCK -> FoldType.CODE_BLOCK;
            case REGION -> FoldType.USER;
            case COMMENT -> FoldType.COMMENT;
            case DOCUMENTATION -> FoldType.DOCUMENTATION;
            case USINGS -> FoldType.IMPORT;
        };
        FoldInfo info = FoldInfo.range(range.start(), range.end(), type);
        return switch (range.kind()) {
            case BLOCK, REGION -> info.withTemplate(new FoldTemplate(0, 0, range.title()));
            case USINGS -> info.withTemplate(new FoldTemplate(0, 0, "using ..."));
            default -> info;
        };
    }

    @Override
    public void insertUpdate(DocumentEvent event, FoldHierarchyTransaction transaction) {
        refresh.schedule(DELAY);
    }

    @Override
    public void removeUpdate(DocumentEvent event, FoldHierarchyTransaction transaction) {
        refresh.schedule(DELAY);
    }

    @Override
    public void changedUpdate(DocumentEvent event, FoldHierarchyTransaction transaction) {
    }

    @Override
    public void removeEmptyNotify(Fold fold) {
    }

    @Override
    public void removeDamagedNotify(Fold fold) {
    }

    @Override
    public void expandNotify(Fold fold) {
    }

    @Override
    public void release() {
        refresh.cancel();
    }

    @MimeRegistration(mimeType = "text/x-cs", service = FoldManagerFactory.class, position = 1000)
    public static final class Factory implements FoldManagerFactory {

        @Override
        public FoldManager createFoldManager() {
            return new CSharpFoldManager();
        }
    }

    /** What <em>Options &gt; Editor &gt; Folding</em> offers to collapse when a file opens. */
    @MimeRegistration(mimeType = "text/x-cs", service = FoldTypeProvider.class)
    public static final class Types implements FoldTypeProvider {

        private static final List<FoldType> TYPES = List.of(FoldType.CODE_BLOCK, FoldType.USER, FoldType.COMMENT,
                FoldType.DOCUMENTATION, FoldType.IMPORT);

        @Override
        @SuppressWarnings("rawtypes") // the interface
        public Collection getValues(Class type) {
            return type == FoldType.class ? TYPES : List.of();
        }

        @Override
        public boolean inheritable() {
            return false;
        }
    }
}
