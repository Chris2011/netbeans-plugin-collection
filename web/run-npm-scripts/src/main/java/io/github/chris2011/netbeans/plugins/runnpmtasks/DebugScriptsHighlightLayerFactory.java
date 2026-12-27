package io.github.chris2011.netbeans.plugins.runnpmtasks;

import javax.swing.text.AttributeSet;
import javax.swing.text.Document;
import javax.swing.text.MutableAttributeSet;
import javax.swing.text.SimpleAttributeSet;
import org.netbeans.api.editor.mimelookup.MimeRegistration;
import org.netbeans.spi.editor.highlighting.HighlightsLayer;
import org.netbeans.spi.editor.highlighting.HighlightsLayerFactory;
import org.netbeans.spi.editor.highlighting.ZOrder;
import org.netbeans.spi.editor.highlighting.support.OffsetsBag;

//@MimeRegistration(mimeType = "text/package+x-json", service = HighlightsLayerFactory.class)
public class DebugScriptsHighlightLayerFactory implements HighlightsLayerFactory {

    @Override
    public HighlightsLayer[] createLayers(Context context) {
        return new HighlightsLayer[]{
            HighlightsLayer.create(
            DebugScriptsHighlightLayerFactory.class.getName(),
            ZOrder.SYNTAX_RACK.forPosition(500),
            true,
            createPrependedTextOffsetsBag(context.getDocument())
            )
        };
    }

    private OffsetsBag createPrependedTextOffsetsBag(Document doc) {
        OffsetsBag preTextBag = new OffsetsBag(doc);

        // Simulieren Sie, dass Sie die Position und den zu prependenden Text haben
        int startOffset = 100; // Beginn der Methode oder eines anderen relevanten Abschnitts
        int endOffset = 101; // Empfohlen wird ein Span von 1, um Duplizierung zu vermeiden
        String virtualText = "Virtual Info: ";

        AttributeSet attrs = new SimpleAttributeSet();
        ((MutableAttributeSet) attrs).addAttribute("virtual-text-prepend", virtualText);

        preTextBag.addHighlight(startOffset, endOffset, attrs);

        return preTextBag;
    }
}
