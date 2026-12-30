package io.github.chris2011.netbeans.plugins.android.preview;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import org.netbeans.api.project.FileOwnerQuery;
import org.netbeans.api.project.Project;
import org.netbeans.modules.gradle.api.execute.RunConfig;
import org.netbeans.modules.gradle.api.execute.RunUtils;
import org.openide.modules.Places;
import org.openide.util.NbBundle.Messages;

/** Asks Gradle for the libraries of an Android module and remembers them. */
@Messages({"LBL_Libraries=Android libraries for the preview", "MSG_NoGradleProject=NetBeans does not know this as a Gradle project",
    "MSG_GradleFailed=Gradle could not list the libraries, see the Output window"})
public final class ProjectLibraries {

    private ProjectLibraries() {
    }

    /** The list of the last call of load; the file does not exist before the first one. */
    public static File listOf(File module) {
        return Places.getUserDirectory().toPath().resolve("android-preview/libraries")
                .resolve(module.getName() + "-" + Integer.toHexString(module.getPath().hashCode()) + ".txt").toFile();
    }

    /** Runs the build script of the project, so only when the user wants it. Takes as long as Gradle does. */
    public static void load(File module) throws IOException {
        Project project = FileOwnerQuery.getOwner(module.toURI());
        if (project == null) {
            throw new IOException(Bundle.MSG_NoGradleProject());
        }
        if (!RunUtils.isProjectTrusted(project, true)) {
            return;
        }
        File list = listOf(module);
        Files.createDirectories(list.getParentFile().toPath());
        Path script = Files.createTempFile("android-libraries", ".gradle");
        try (InputStream template = ProjectLibraries.class.getResourceAsStream("libraries.gradle")) {
            Files.writeString(script, new String(template.readAllBytes(), StandardCharsets.UTF_8)
                    .replace("@MODULE@", literal(module)).replace("@OUTPUT@", literal(list)));
            RunConfig gradle = RunUtils.createRunConfig(project, "netBeansPreviewLibraries", Bundle.LBL_Libraries(), Set.<RunConfig.ExecFlag>of(),
                    "--no-configuration-cache", "-I", script.toString(), "netBeansPreviewLibraries");
            if (RunUtils.executeGradle(gradle, "").result() != 0) {
                throw new IOException(Bundle.MSG_GradleFailed());
            }
        } finally {
            Files.delete(script);
        }
    }

    /** As a text in single quotes of a Groovy script. */
    private static String literal(File file) {
        return file.getPath().replace("\\", "/").replace("'", "\\'");
    }
}
