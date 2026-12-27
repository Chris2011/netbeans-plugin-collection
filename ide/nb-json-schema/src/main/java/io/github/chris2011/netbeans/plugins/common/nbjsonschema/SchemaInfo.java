package io.github.chris2011.netbeans.plugins.common.nbjsonschema;

import java.util.ArrayList;
import java.util.List;

/**
 * Beschreibt ein entfernbares JSON-Schema (Name, URL, Dateiname).
 */
public class SchemaInfo {

    private final String name;
    private final String url;
    private final String filename;
    private String description;
    private List<String> fileMatchPatterns = new ArrayList<>();

    public SchemaInfo(String name, String url, String filename) {
        this.name = name;
        this.url = url;
        this.filename = filename;
    }

    public String getName() {
        return name;
    }

    public String getUrl() {
        return url;
    }

    public String getFilename() {
        return filename;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public List<String> getFileMatchPatterns() {
        return fileMatchPatterns;
    }

    public void setFileMatchPatterns(List<String> fileMatchPatterns) {
        this.fileMatchPatterns = fileMatchPatterns != null ? fileMatchPatterns : new ArrayList<>();
    }

    @Override
    public String toString() {
        return name;
    }
}
