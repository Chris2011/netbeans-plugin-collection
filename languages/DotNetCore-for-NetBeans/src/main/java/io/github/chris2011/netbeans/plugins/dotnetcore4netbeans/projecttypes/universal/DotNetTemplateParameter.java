package io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.projecttypes.universal;

import java.util.List;
import java.util.ArrayList;

/**
 * Represents a parameter for a .NET CLI template.
 */
public class DotNetTemplateParameter {
    private final String name;
    private final String description;
    private final String type;
    private final String defaultValue;
    private final List<String> choices;
    private final boolean isRequired;

    public DotNetTemplateParameter(String name, String description, String type,
                                   String defaultValue, List<String> choices, boolean isRequired) {
        this.name = name;
        this.description = description;
        this.type = type;
        this.defaultValue = defaultValue;
        this.choices = choices != null ? choices : new ArrayList<>();
        this.isRequired = isRequired;
    }

    public String getName() { return name; }
    public String getDescription() { return description; }
    public String getType() { return type; }
    public String getDefaultValue() { return defaultValue; }
    public List<String> getChoices() { return choices; }
    public boolean isRequired() { return isRequired; }
    public boolean hasChoices() { return !choices.isEmpty(); }

    public boolean isBoolean() {
        return "bool".equalsIgnoreCase(type) || choices.contains("true") || choices.contains("false");
    }

    public boolean isChoice() {
        return !choices.isEmpty() && choices.size() > 1;
    }

    @Override
    public String toString() {
        return name + " (" + type + ")" + (isRequired ? " [required]" : "");
    }
}
