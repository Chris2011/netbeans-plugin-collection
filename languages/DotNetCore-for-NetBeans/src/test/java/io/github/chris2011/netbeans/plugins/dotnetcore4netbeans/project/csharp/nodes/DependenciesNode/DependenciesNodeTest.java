package io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.project.csharp.nodes.DependenciesNode;

import static org.junit.Assert.assertEquals;

import java.util.List;
import org.junit.Test;

public class DependenciesNodeTest {

    @Test
    public void packageMayHaveAVersion() {
        assertEquals(List.of("package", "Serilog"), DependenciesNode.packageArguments(" Serilog "));
        assertEquals(List.of("package", "Serilog"), DependenciesNode.packageArguments("Serilog@"));
        assertEquals(List.of("package", "Serilog", "--version", "4.0.0"), DependenciesNode.packageArguments("Serilog@4.0.0"));
    }
}
