package io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.filetypes.cs.lsp;

import java.net.URI;
import java.util.Set;
import java.util.function.Consumer;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.Document;
import javax.swing.text.Element;
import org.netbeans.api.editor.mimelookup.MimeLookup;
import org.netbeans.api.editor.mimelookup.MimeRegistration;
import org.netbeans.api.editor.settings.FontColorSettings;
import org.netbeans.modules.editor.NbEditorUtilities;
import org.netbeans.spi.editor.highlighting.HighlightsLayer;
import org.netbeans.spi.editor.highlighting.HighlightsLayerFactory;
import org.netbeans.spi.editor.highlighting.ZOrder;
import org.netbeans.spi.editor.highlighting.support.OffsetsBag;
import org.openide.filesystems.FileObject;

/** Draws code nobody needs in the color "Unused Element" of the options, as Java and PHP do. */
final class UnusedCodeHighlighting implements Consumer<Set<String>> {

    private static final String MIME_TYPE = "text/x-cs";
    private static final String COLOR = "mod-unused";

    private final Document document;
    private final OffsetsBag bag;

    private UnusedCodeHighlighting(Document document) {
        this.document = document;
        bag = new OffsetsBag(document, true);
    }

    /** One for each document, it lives as long as that. */
    private static synchronized OffsetsBag bag(Document document) {
        UnusedCodeHighlighting known = (UnusedCodeHighlighting) document.getProperty(UnusedCodeHighlighting.class);
        if (known == null) {
            known = new UnusedCodeHighlighting(document);
            document.putProperty(UnusedCodeHighlighting.class, known);
            CSharpDiagnostics.getInstance().addListener(new Weak(known));
            known.draw();
        }
        return known.bag;
    }

    @Override
    public void accept(Set<String> files) {
        FileObject file = NbEditorUtilities.getFileObject(document);
        if (file != null && files.contains(uri(file))) {
            document.render(this::draw); // keeps the text and the places together
        }
    }

    private static String uri(FileObject file) {
        URI uri = file.toURI();
        return uri.toString().replaceFirst("^file:/(?!/)", "file:///");
    }

    private void draw() {
        FileObject file = NbEditorUtilities.getFileObject(document);
        FontColorSettings colors = MimeLookup.getLookup(MIME_TYPE).lookup(FontColorSettings.class);
        AttributeSet color = colors == null ? null : colors.getTokenFontColors(COLOR);
        if (file == null || color == null) {
            return;
        }
        OffsetsBag now = new OffsetsBag(document, true);
        try {
            String text = document.getText(0, document.getLength());
            for (Diagnostic found : CSharpDiagnostics.getInstance().of(uri(file))) {
                if (found.unused()) {
                    int start = offset(found.line(), found.column());
                    now.addHighlight(start, end(text, found, offset(found.endLine(), found.endColumn())), color);
                }
            }
            for (int[] member : UnusedMembers.find(text)) {
                now.addHighlight(member[0], member[1], color);
            }
        } catch (BadLocationException ex) {
            return; // changed since the server looked, it looks again
        }
        bag.setHighlights(now);
        now.discard();
    }

    /** The compiler only names the first word of code that never runs. */
    private static int end(String text, Diagnostic found, int end) {
        int semicolon = found.code().equals("CS0162") ? text.indexOf(';', end) : -1;
        int line = text.indexOf('\n', end);
        return semicolon >= 0 && (line < 0 || semicolon < line) ? semicolon + 1 : end;
    }

    private int offset(int line, int column) throws BadLocationException {
        Element element = document.getDefaultRootElement().getElement(line);
        if (element == null || element.getStartOffset() + column > document.getLength()) {
            throw new BadLocationException(null, line);
        }
        return element.getStartOffset() + column;
    }

    /** Does not keep the document in memory. */
    private static final class Weak extends java.lang.ref.WeakReference<UnusedCodeHighlighting> implements Consumer<Set<String>> {

        Weak(UnusedCodeHighlighting highlighting) {
            super(highlighting);
        }

        @Override
        public void accept(Set<String> files) {
            UnusedCodeHighlighting highlighting = get();
            if (highlighting == null) {
                CSharpDiagnostics.getInstance().removeListener(this);
            } else {
                highlighting.accept(files);
            }
        }
    }

    @MimeRegistration(mimeType = MIME_TYPE, service = HighlightsLayerFactory.class)
    public static final class Factory implements HighlightsLayerFactory {

        @Override
        public HighlightsLayer[] createLayers(Context context) {
            return new HighlightsLayer[]{HighlightsLayer.create(UnusedCodeHighlighting.class.getName(),
                ZOrder.SYNTAX_RACK.forPosition(5000), true, bag(context.getDocument()))}; // above the colors of the server
        }
    }
}
