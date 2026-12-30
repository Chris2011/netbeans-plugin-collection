package io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.designer;

import java.io.IOException;
import org.openide.filesystems.FileObject;

/** Which C# files belong to a form: Form1.cs has the code of the user, Form1.Designer.cs the one of the designer. */
public final class FormFiles {

    /** Only for the tabs of the editor, the files themselves are {@code text/x-cs}. */
    public static final String MIME_TYPE = "text/x-cs-form";
    private static final String DESIGNER = ".Designer";

    private FormFiles() {
    }

    /** The file that describes the form; null when the file belongs to none. */
    public static FileObject designerFile(FileObject file) {
        if (!file.hasExt("cs") || file.getParent() == null) {
            return null;
        }
        FileObject designer = file.getName().endsWith(DESIGNER) ? file : file.getParent().getFileObject(file.getName() + DESIGNER, "cs");
        try { // migrations of Entity Framework and resources have such a file too
            return designer != null && designer.asText().contains("void InitializeComponent()") ? designer : null;
        } catch (IOException ex) {
            return null; // deleted meanwhile
        }
    }
}
