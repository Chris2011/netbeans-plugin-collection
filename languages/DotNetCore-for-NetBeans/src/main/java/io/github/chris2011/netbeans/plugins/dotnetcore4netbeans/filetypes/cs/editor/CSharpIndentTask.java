package io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.filetypes.cs.editor;

import javax.swing.text.BadLocationException;
import javax.swing.text.Document;
import org.netbeans.api.editor.mimelookup.MimeRegistration;
import org.netbeans.modules.editor.indent.api.IndentUtils;
import org.netbeans.modules.editor.indent.spi.Context;
import org.netbeans.modules.editor.indent.spi.ExtraLock;
import org.netbeans.modules.editor.indent.spi.IndentTask;

/** Indents a new line after the line above it. Formatting is the job of the language server. */
final class CSharpIndentTask implements IndentTask {

    private final Context context;

    private CSharpIndentTask(Context context) {
        this.context = context;
    }

    @Override
    public void reindent() throws BadLocationException {
        Document document = context.document();
        int start = context.lineStartOffset(context.startOffset());
        String text = document.getText(0, document.getLength());
        int above = start; // start of the last line with text above
        String line = "";
        while (above > 0 && line.isBlank()) {
            int end = above - 1;
            above = text.lastIndexOf('\n', end - 1) + 1;
            line = text.substring(above, end);
        }
        int end = text.indexOf('\n', start);
        String current = text.substring(start, end < 0 ? text.length() : end);
        int indent = line.isBlank() ? 0 : context.lineIndent(above);
        context.modifyIndent(start, indent(line, indent, current, IndentUtils.indentLevelSize(document)));
    }

    static int indent(String above, int aboveIndent, String line, int size) {
        String code = above.replaceFirst("\\s*//.*$", "").strip();
        boolean opens = code.endsWith("{") || code.endsWith("(") || code.matches("(case\\b.*|default\\s*):");
        boolean closes = line.strip().startsWith("}") || line.strip().startsWith(")");
        return Math.max(0, aboveIndent + (opens ? size : 0) - (closes ? size : 0));
    }

    @Override
    public ExtraLock indentLock() {
        return null;
    }

    @MimeRegistration(mimeType = "text/x-cs", service = IndentTask.Factory.class)
    public static final class Factory implements IndentTask.Factory {

        @Override
        public IndentTask createTask(Context context) {
            return new CSharpIndentTask(context);
        }
    }
}
