package io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.filetypes.cs.editor;

import javax.swing.Action;
import javax.swing.text.EditorKit;
import javax.swing.text.TextAction;
import org.netbeans.api.editor.mimelookup.MimeRegistration;
import org.netbeans.modules.editor.NbEditorKit;

/** The editor for C#. Without a kit of its own a file opens as plain text: no folds, hints or comment actions. */
@MimeRegistration(mimeType = "text/x-cs", service = EditorKit.class)
public class CSharpEditorKit extends NbEditorKit {

    private static final String LINE_COMMENT = "//";

    @Override
    public String getContentType() {
        return "text/x-cs";
    }

    @Override
    protected Action[] createActions() {
        return TextAction.augmentList(super.createActions(), new Action[] {
            new CommentAction(LINE_COMMENT),
            new UncommentAction(LINE_COMMENT),
            new ToggleCommentAction(LINE_COMMENT)
        });
    }
}
