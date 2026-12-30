package io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.projecttypes.universal;

import java.io.File;
import java.util.List;
import org.junit.Before;
import org.junit.Test;
import org.openide.WizardDescriptor;

import static org.junit.Assert.assertEquals;

public class ProjectCreationTest {

    private final File folder = new File("work").getAbsoluteFile();
    private final WizardDescriptor wizard = new WizardDescriptor() { };

    @Before
    public void fill() {
        wizard.putProperty("projectTemplate", new DotNetTemplate("Console App", "console", "[C#],F#,VB", "Common/Console"));
        wizard.putProperty("projectName", "App");
        wizard.putProperty("solutionName", "All");
        wizard.putProperty("solutionDir", folder);
        wizard.putProperty("language", "C#");
        wizard.putProperty("templateParameters", List.of(
                new DotNetTemplateParameter("framework", "", "choice", "net9.0", List.of("net8.0", "net9.0"), false),
                new DotNetTemplateParameter("aot", "", "bool", "false", List.of(), false),
                new DotNetTemplateParameter("langVersion", "", "text", null, List.of(), false)));
        wizard.putProperty("param_framework", "net9.0");
        wizard.putProperty("param_aot", false);
        wizard.putProperty("param_langVersion", "");
    }

    private List<List<String>> commands(String mode, int sdk) {
        wizard.putProperty("solutionMode", mode);
        return new ProjectCreation(wizard).commands(sdk);
    }

    @Test
    public void createsProjectAndSolution() {
        String project = new File(folder, "App").getPath();
        assertEquals(List.of(
                List.of("new", "sln", "-n", "All"),
                List.of("new", "console", "-lang", "C#", "-n", "App", "-o", project),
                List.of("sln", "All.sln", "add", new File(project, "App.csproj").getPath())),
                commands("projectWithSolution", 9));
    }

    @Test
    public void usesLanguageAndFolderOfTheUser() {
        wizard.putProperty("language", "F#");
        wizard.putProperty("sameDir", true);
        List<List<String>> commands = commands("projectWithSolution", 9);
        assertEquals(List.of("new", "console", "-lang", "F#", "-n", "App", "-o", folder.getPath()), commands.get(1));
        assertEquals(new File(folder, "App.fsproj").getPath(), commands.get(2).get(3));
    }

    @Test
    public void passesOnlyChangedParameters() {
        wizard.putProperty("param_framework", "net8.0");
        wizard.putProperty("param_aot", true);
        List<String> create = commands("projectOnly", 9).get(0);
        assertEquals(List.of("--framework", "net8.0", "--aot", "true"), create.subList(8, create.size()));
    }

    @Test
    public void netFrameworkHasAnOptionOfItsOwn() {
        wizard.putProperty("param_framework", "net48");
        List<String> create = commands("projectOnly", 9).get(0);
        assertEquals(List.of("--target-framework-override", "net48", "--langVersion", "latest"), create.subList(8, create.size()));
        wizard.putProperty("language", "F#");
        create = commands("projectOnly", 9).get(0);
        assertEquals(List.of("--target-framework-override", "net48"), create.subList(8, create.size()));
    }

    @Test
    public void windowsFormsStartsWithoutTheGeneratedClass() {
        assertEquals("  Application.EnableVisualStyles();\n  Application.SetCompatibleTextRenderingDefault(false);\n  Run();",
                ProjectCreation.forNetFramework("  ApplicationConfiguration.Initialize();\n  Run();"));
    }

    @Test
    public void projectOnlyHasNoSolution() {
        assertEquals(1, commands("projectOnly", 9).size());
    }

    @Test
    public void solutionOnlyStaysInTheFormatThePluginReads() {
        assertEquals(List.of(List.of("new", "sln", "-n", "All", "--format", "sln")), commands("solutionOnly", 10));
    }

    @Test
    public void addsToTheSolutionTheUserChose() {
        File existing = new File(folder, "other/Existing.sln");
        wizard.putProperty("existingSolution", existing.getPath());
        List<List<String>> commands = commands("addToExisting", 9);
        String project = new File(existing.getParentFile(), "App").getPath();
        assertEquals(project, commands.get(0).get(7));
        assertEquals(List.of("sln", "Existing.sln", "add", new File(project, "App.csproj").getPath()), commands.get(1));
    }
}
