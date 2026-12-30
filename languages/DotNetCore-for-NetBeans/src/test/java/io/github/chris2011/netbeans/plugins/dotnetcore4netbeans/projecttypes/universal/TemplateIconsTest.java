package io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.projecttypes.universal;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

import java.util.List;
import org.junit.Test;

public class TemplateIconsTest {

    @Test
    public void iconsFollowShortNameAndTags() {
        assertEquals("console", icon("console", "Common/Console"));
        assertEquals("library", icon("classlib", "Common/Library"));
        assertEquals("blazor", icon("blazorwasm", "Web/Blazor/WebAssembly/PWA"));
        assertEquals("api", icon("webapi", "Web/WebAPI/Web API/API/Service"));
        assertEquals("web", icon("mvc", "Web/MVC"));
        assertEquals("react", icon("react", "Web/MVC/SPA"));
        assertEquals("worker", icon("worker", "Common/Worker/Web"));
        assertEquals("test", icon("xunit", "Test/xUnit/Desktop/Web"));
        assertEquals("playwright", icon("nunit-playwright", "Test/NUnit/Playwright/Desktop/Web"));
        assertEquals("windows", icon("winforms", "Common/WinForms"));
        assertEquals("other", icon("mine", ""));
    }

    @Test
    public void everyIconExists() {
        for (String category : List.of("Console Applications", "Libraries", "Web Development", "Desktop Development",
                "Mobile Development", "Testing", "Services", "Solution", "Other")) {
            assertNotNull(category, TemplateIcons.class.getResource("icons/" + TemplateIcons.categoryName(category) + ".svg"));
        }
        for (String name : List.of("angular", "react", "blazor", "api", "worker", "playwright", "windows")) {
            assertNotNull(name, TemplateIcons.class.getResource("icons/" + name + ".svg"));
        }
    }

    private static String icon(String shortName, String tags) {
        return TemplateIcons.name(new DotNetTemplate("Any", shortName, "[C#]", tags));
    }
}
