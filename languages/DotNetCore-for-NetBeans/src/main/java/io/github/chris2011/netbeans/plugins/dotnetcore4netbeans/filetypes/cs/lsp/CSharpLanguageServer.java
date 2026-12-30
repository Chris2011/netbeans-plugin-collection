package io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.filetypes.cs.lsp;

import io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.options.DotnetCliOptions;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.netbeans.api.editor.mimelookup.MimeRegistration;
import org.netbeans.api.project.Project;
import org.netbeans.modules.lsp.client.spi.LanguageServerProvider;
import org.netbeans.modules.lsp.client.spi.ServerRestarter;
import org.openide.filesystems.FileUtil;
import org.openide.modules.Places;
import org.openide.util.Lookup;

/** Code completion, Go to Declaration, Find Usages, errors and semantic colors for C#: starts csharp-ls. */
@MimeRegistration(mimeType = "text/x-cs", service = LanguageServerProvider.class)
public class CSharpLanguageServer implements LanguageServerProvider {

    private static final Logger LOG = Logger.getLogger(CSharpLanguageServer.class.getName());

    @Override
    public LanguageServerDescription startServer(Lookup lookup) {
        Project project = lookup.lookup(Project.class);
        File folder = project == null ? null : FileUtil.toFile(project.getProjectDirectory());
        if (folder == null) {
            return null; // a file outside of any project: the server could not resolve anything
        }
        File server = CSharpServerInstallation.find();
        if (server == null) {
            CSharpServerInstallation.offer(lookup.lookup(ServerRestarter.class));
            return null;
        }
        List<String> command = new ArrayList<>(List.of(server.getPath()));
        File solution = solution(folder);
        if (solution != null) {
            command.addAll(List.of("--solution", solution.getPath()));
            folder = solution.getParentFile();
        }
        ProcessBuilder builder = new ProcessBuilder(command).directory(folder)
                .redirectError(Places.getCacheSubfile("csharp-ls.log")); // nobody reads it: a full pipe would stop the server
        String cli = DotnetCliOptions.getInstance().getDotnetCli();
        File dotnet = cli == null ? null : new File(cli).getAbsoluteFile().getParentFile();
        if (dotnet != null && new File(dotnet, "sdk").isDirectory()) {
            builder.environment().put("DOTNET_ROOT", dotnet.getPath()); // the .NET of the options, not only an installed one
        }
        try {
            Process process = builder.start();
            ServerConnection connection = new ServerConnection(process.getInputStream(), process.getOutputStream());
            return LanguageServerDescription.create(connection.input(), connection.output(), process);
        } catch (IOException ex) {
            LOG.log(Level.WARNING, "csharp-ls did not start", ex);
            return null;
        }
    }

    /** The solution next to the project or in a folder above it: with it the server knows the other projects too. */
    static File solution(File folder) {
        for (File f = folder; f != null; f = f.getParentFile()) {
            File[] solutions = f.listFiles((dir, name) -> name.endsWith(".sln") || name.endsWith(".slnx"));
            if (solutions != null && solutions.length > 0) {
                Arrays.sort(solutions);
                return solutions[0];
            }
        }
        return null;
    }
}
