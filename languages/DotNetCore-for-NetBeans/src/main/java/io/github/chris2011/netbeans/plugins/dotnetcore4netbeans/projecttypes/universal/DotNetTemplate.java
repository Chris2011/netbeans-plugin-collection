package io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.projecttypes.universal;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/**
 * Represents a .NET CLI project template with categorization information.
 */
public class DotNetTemplate {
    private final String displayName;
    private final String shortName;
    private final List<String> languages;
    private final List<String> tags;
    private final String category;
    private final String description;

    public DotNetTemplate(String displayName, String shortName, String languages, String tags) {
        this.displayName = displayName;
        this.shortName = shortName;
        this.languages = parseLanguages(languages);
        this.tags = parseTags(tags);
        this.category = determineCategory(this.tags);
        this.description = generateDescription();
    }

    private List<String> parseLanguages(String languages) {
        if (languages == null || languages.trim().isEmpty()) {
            return Arrays.asList("C#");
        }
        // Remove brackets and split by comma
        String cleaned = languages.replaceAll("[\\[\\]]", "");
        return Arrays.asList(cleaned.split(","));
    }

    private List<String> parseTags(String tags) {
        if (tags == null || tags.trim().isEmpty()) {
            return Arrays.asList();
        }
        return Arrays.asList(tags.split("/"));
    }

    private String determineCategory(List<String> tags) {
        System.out.println("[DotNetTemplate] Determining category for: " + displayName);
        System.out.println("[DotNetTemplate]   Tags: " + tags);

        // Categorize based on tags (check each tag part)
        for (String tag : tags) {
            String lowerTag = tag.toLowerCase();
            System.out.println("[DotNetTemplate]   Checking tag: '" + lowerTag + "'");

            if (lowerTag.contains("web") || lowerTag.contains("blazor") || lowerTag.contains("webapi") || lowerTag.contains("webassembly")) {
                System.out.println("[DotNetTemplate]   → Category: Web Development");
                return "Web Development";
            } else if (lowerTag.contains("winforms")) {
                System.out.println("[DotNetTemplate]   → Category: Desktop Development");
                return "Desktop Development";
            } else if (lowerTag.contains("wpf")) {
                System.out.println("[DotNetTemplate]   → Category: Desktop Development");
                return "Desktop Development";
            } else if (lowerTag.contains("android") || lowerTag.contains("ios") || lowerTag.contains("maui")) {
                System.out.println("[DotNetTemplate]   → Category: Mobile Development");
                return "Mobile Development";
            } else if (lowerTag.contains("test") || lowerTag.contains("mstest") || lowerTag.contains("nunit") || lowerTag.contains("xunit")) {
                System.out.println("[DotNetTemplate]   → Category: Testing");
                return "Testing";
            } else if (lowerTag.contains("library")) {
                System.out.println("[DotNetTemplate]   → Category: Libraries");
                return "Libraries";
            } else if (lowerTag.contains("console")) {
                System.out.println("[DotNetTemplate]   → Category: Console Applications");
                return "Console Applications";
            } else if (lowerTag.contains("config")) {
                System.out.println("[DotNetTemplate]   → Category: Configuration");
                return "Configuration";
            } else if (lowerTag.contains("solution")) {
                System.out.println("[DotNetTemplate]   → Category: Solution");
                return "Solution";
            } else if (lowerTag.contains("grpc")) {
                System.out.println("[DotNetTemplate]   → Category: Services");
                return "Services";
            }
        }

        // Default categorization based on template name
        String lowerName = displayName.toLowerCase();
        System.out.println("[DotNetTemplate]   No tag match, checking display name: '" + lowerName + "'");

        if (lowerName.contains("web") || lowerName.contains("api") || lowerName.contains("blazor")) {
            System.out.println("[DotNetTemplate]   → Category: Web Development (by name)");
            return "Web Development";
        } else if (lowerName.contains("winforms")) {
            System.out.println("[DotNetTemplate]   → Category: Desktop Development (by name)");
            return "Desktop Development";
        } else if (lowerName.contains("wpf")) {
            System.out.println("[DotNetTemplate]   → Category: Desktop Development (by name)");
            return "Desktop Development";
        } else if (lowerName.contains("android") || lowerName.contains("ios") || lowerName.contains("maui")) {
            System.out.println("[DotNetTemplate]   → Category: Mobile Development (by name)");
            return "Mobile Development";
        } else if (lowerName.contains("test")) {
            System.out.println("[DotNetTemplate]   → Category: Testing (by name)");
            return "Testing";
        } else if (lowerName.contains("library") || lowerName.contains("bibliothek")) {
            System.out.println("[DotNetTemplate]   → Category: Libraries (by name)");
            return "Libraries";
        } else if (lowerName.contains("console") || lowerName.contains("konsole")) {
            System.out.println("[DotNetTemplate]   → Category: Console Applications (by name)");
            return "Console Applications";
        }

        System.out.println("[DotNetTemplate]   → Category: Other (default)");
        return "Other";
    }

    private String generateDescription() {
        StringBuilder desc = new StringBuilder();
        desc.append(displayName);

        if (!languages.isEmpty()) {
            desc.append(" (").append(String.join(", ", languages)).append(")");
        }

        if (!tags.isEmpty()) {
            desc.append(" - ").append(String.join(", ", tags));
        }

        return desc.toString();
    }

    // Getters
    public String getDisplayName() { return displayName; }
    public String getShortName() { return shortName; }
    public List<String> getLanguages() { return languages; }
    public List<String> getTags() { return tags; }
    public String getCategory() { return category; }
    public String getDescription() { return description; }

    public boolean supportsLanguage(String language) {
        return languages.contains(language);
    }

    public boolean hasTag(String tag) {
        return tags.contains(tag);
    }

    @Override
    public String toString() {
        return displayName;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (obj == null || getClass() != obj.getClass()) return false;
        DotNetTemplate template = (DotNetTemplate) obj;
        return Objects.equals(shortName, template.shortName);
    }

    @Override
    public int hashCode() {
        return Objects.hash(shortName);
    }
}