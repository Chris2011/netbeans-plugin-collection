package io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.projecttypes.universal;

import java.util.List;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class DotNetTemplateServiceTest {

    @Test
    public void readsTheTableOfTemplates() {
        List<DotNetTemplate> templates = DotNetTemplateService.parseTemplates(List.of(
                "These templates matched your input: --type='project'", "",
                "Template Name                       Short Name    Language    Tags               ",
                "----------------------------------  ------------  ----------  -------------------",
                "ASP.NET Core Web App (Razor Pages)  webapp,razor  [C#]        Web/MVC/Razor Pages",
                "WPF Application                     wpf           [C#],VB     Common/WPF         ",
                "Without a language                  other                     Common             ", ""));

        assertEquals(3, templates.size());
        assertEquals("webapp", templates.get(0).getShortName());
        assertEquals("Web Development", templates.get(0).getCategory());
        assertEquals(List.of("C#", "VB"), templates.get(1).getLanguages());
        assertEquals("Desktop Development", templates.get(1).getCategory());
        assertEquals(List.of("C#"), templates.get(2).getLanguages());
    }

    @Test
    public void readsOnlyTheOptionsOfTheTemplate() {
        List<DotNetTemplateParameter> parameters = DotNetTemplateService.parseParameters(List.of(
                "Options:", "  -n, --name <name>       The name for the output", "",
                "Template options:",
                "  -f, --framework <net8.0|net9.0>  The target framework for the project.",
                "                                   Type: choice",
                "                                     net9.0  Target net9.0",
                "                                   Default: net9.0",
                "  --langVersion <langVersion>      Sets the LangVersion property",
                "                                   Type: text",
                "  --aot                            Whether to publish as native AOT.",
                "                                   Type: bool",
                "                                   Default: false", "",
                "To see help for other template languages (F#, VB), use --language option:"));

        assertEquals(3, parameters.size());
        assertEquals("framework", parameters.get(0).getName());
        assertEquals(List.of("net8.0", "net9.0"), parameters.get(0).getChoices());
        assertEquals("net9.0", parameters.get(0).getDefaultValue());
        assertEquals("langVersion", parameters.get(1).getName());
        assertTrue(parameters.get(2).isBoolean());
    }

    @Test
    public void nothingToReadIsNoError() {
        assertTrue(DotNetTemplateService.parseTemplates(List.of("No templates found.")).isEmpty());
        assertTrue(DotNetTemplateService.parseParameters(List.of("Options:")).isEmpty());
    }

    @Test
    public void netFrameworkOnlyForTemplatesThatKnowIt() {
        List<DotNetTemplateParameter> parameters = List.of(new DotNetTemplateParameter("framework", "", "choice", "net9.0",
                List.of("net8.0", "net9.0"), false));
        assertEquals(List.of("net8.0", "net9.0", "net481", "net48", "net472", "net462"),
                DotNetTemplateService.withNetFramework("console", parameters).get(0).getChoices());
        assertEquals(parameters, DotNetTemplateService.withNetFramework("webapi", parameters));
    }
}
