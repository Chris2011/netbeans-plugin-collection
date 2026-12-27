package io.github.chris2011.netbeans.plugins.common.nbjsonschema;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.event.KeyEvent;
import javax.swing.Action;
import javax.swing.text.BadLocationException;
import javax.swing.text.Document;
import javax.swing.text.JTextComponent;
import org.netbeans.api.editor.completion.Completion;
import org.netbeans.spi.editor.completion.CompletionDocumentation;
import org.netbeans.spi.editor.completion.CompletionItem;
import org.netbeans.spi.editor.completion.CompletionResultSet;
import org.netbeans.spi.editor.completion.CompletionTask;
import org.netbeans.spi.editor.completion.support.AsyncCompletionTask;
import org.netbeans.spi.editor.completion.support.CompletionUtilities;
import org.openide.util.Lookup;

/**
 * Custom CompletionItem für JSON Schema Properties mit Documentation Support.
 */
public class JsonSchemaCompletionItem implements CompletionItem {

    private final String text;
    private final String description;
    private final int caretOffset;
    private final int sortPriority;

    public JsonSchemaCompletionItem(String text, String description, int caretOffset, int sortPriority) {
        this.text = text;
        this.description = description;
        this.caretOffset = caretOffset;
        this.sortPriority = sortPriority;
    }

    @Override
    public void defaultAction(JTextComponent component) {
        try {
            Document doc = component.getDocument();
            doc.insertString(caretOffset, text, null);
            // Setze Cursor nach dem eingefügten Text
            component.setCaretPosition(caretOffset + text.length());
            Completion.get().hideAll();
        } catch (BadLocationException ex) {
            // Ignore
        }
    }

    @Override
    public void processKeyEvent(KeyEvent evt) {
        // No special key processing
    }

    @Override
    public int getPreferredWidth(Graphics g, Font defaultFont) {
        return CompletionUtilities.getPreferredWidth(text, null, g, defaultFont);
    }

    @Override
    public void render(Graphics g, Font defaultFont, Color defaultColor, Color backgroundColor, int width, int height, boolean selected) {
        CompletionUtilities.renderHtml(null, text, null, g, defaultFont, defaultColor, width, height, selected);
    }

    @Override
    public CompletionTask createDocumentationTask() {
        if (description == null || description.isEmpty()) {
            return null;
        }

        return new AsyncCompletionTask(new org.netbeans.spi.editor.completion.support.AsyncCompletionQuery() {
            @Override
            protected void query(CompletionResultSet resultSet, Document doc, int caretOffset) {
                resultSet.setDocumentation(new JsonSchemaDocumentation(text, description));
                resultSet.finish();
            }
        });
    }

    @Override
    public CompletionTask createToolTipTask() {
        return null;
    }

    @Override
    public boolean instantSubstitution(JTextComponent component) {
        return false;
    }

    @Override
    public int getSortPriority() {
        return sortPriority;
    }

    @Override
    public CharSequence getSortText() {
        return text;
    }

    @Override
    public CharSequence getInsertPrefix() {
        return text;
    }

    /**
     * Inner class für Documentation Window.
     */
    private static class JsonSchemaDocumentation implements CompletionDocumentation {

        private final String propertyName;
        private final String description;

        public JsonSchemaDocumentation(String propertyName, String description) {
            this.propertyName = propertyName;
            this.description = description;
        }

        @Override
        public String getText() {
            StringBuilder sb = new StringBuilder();
            sb.append("<html><body>");
            sb.append("<h3>").append(propertyName).append("</h3>");
            sb.append("<p>").append(description != null ? description : "No description available").append("</p>");
            sb.append("</body></html>");
            return sb.toString();
        }

        @Override
        public java.net.URL getURL() {
            return null;
        }

        @Override
        public CompletionDocumentation resolveLink(String link) {
            return null;
        }

        @Override
        public Action getGotoSourceAction() {
            return null;
        }
    }
}
