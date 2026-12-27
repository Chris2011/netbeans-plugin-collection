package io.github.chris2011.netbeans.plugins.common.nbjsonschema;

import com.fasterxml.jackson.core.JsonParseException;
import com.fasterxml.jackson.databind.JsonMappingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import javax.swing.event.ChangeListener;
import org.everit.json.schema.Schema;
import org.everit.json.schema.ValidationException;
import org.everit.json.schema.loader.SchemaLoader;
import org.json.JSONObject;
import org.netbeans.modules.csl.api.Error;
import org.netbeans.modules.csl.api.Severity;
import org.netbeans.modules.csl.spi.ParserResult;
import org.netbeans.modules.parsing.api.Snapshot;
import org.netbeans.modules.parsing.api.Task;
import org.netbeans.modules.parsing.spi.Parser;
import org.netbeans.modules.parsing.spi.SourceModificationEvent;
import org.openide.filesystems.FileObject;

/**
 * Parser-Implementation für JSON-Schema-Validierung ohne interne
 * NetBeans-Abhängigkeiten. Nutzt Jackson zum Parsen der JSON-Struktur und
 * Everit für Schema-Validierung.
 */
public class JsonSchemaParser extends Parser {

    private Snapshot snapshot;
    private final List<Error> errors = new ArrayList<>();
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    public void parse(Snapshot snapshot, Task task, SourceModificationEvent event) {
        this.snapshot = snapshot;
        errors.clear();
        String text = snapshot.getText().toString();

        // JSON-Syntax-Check mit Jackson
        try {
            JsonNode jsonNode = objectMapper.readTree(text);
        } catch (JsonParseException | JsonMappingException pmex) {
            com.fasterxml.jackson.core.JsonLocation loc = pmex.getLocation();
            errors.add(new SimpleError(
                "JSON-Syntaxfehler: " + pmex.getOriginalMessage(),
                loc.getLineNr(),
                loc.getColumnNr()
            ));
            return;
        } catch (IOException ioex) {
            errors.add(new SimpleError(
                "Fehler beim Parsen des Dokuments: " + ioex.getMessage()
            ));
            return;
        }

        // Schema laden und validieren
        SchemaManager.getDefault()
            .getForFile(snapshot.getSource().getFileObject())
            .ifPresent(info -> {
                try {
                    Path schemaPath = SchemaManager.getDefault().fetch(info);
                    String schemaText = Files.readString(schemaPath, StandardCharsets.UTF_8);
                    JSONObject rawSchema = new JSONObject(schemaText);
                    Schema schema = SchemaLoader.load(rawSchema);
                    schema.validate(new JSONObject(text));
                } catch (ValidationException ve) {
                    ve.getCausingExceptions().forEach(sub
                        -> errors.add(new SimpleError(sub.getMessage()))
                    );
                } catch (IOException ioex) {
                    errors.add(new SimpleError(
                        "Schema-Ladefehler: " + ioex.getMessage()
                    ));
                }
            });
    }

    @Override
    public Result getResult(Task task) {
        return new JsonSchemaResult(snapshot, errors);
    }

    @Override
    public void addChangeListener(ChangeListener changeListener) {
        // nicht benötigt
    }

    @Override
    public void removeChangeListener(ChangeListener changeListener) {
        // nicht benötigt
    }

    private static class JsonSchemaResult extends ParserResult {

        private final List<? extends Error> diagnostics;

        protected JsonSchemaResult(Snapshot snapshot, List<? extends Error> diagnostics) {
            super(snapshot);
            this.diagnostics = diagnostics;
        }

        @Override
        public List<? extends Error> getDiagnostics() {
            return diagnostics;
        }

        protected void cancel() {
            // keine Abbruch-Logik
        }

        @Override
        protected void invalidate() {
//            throw new UnsupportedOperationException("Not supported yet."); // Generated from nbfs://nbhost/SystemFileSystem/Templates/Classes/Code/GeneratedMethodBody
        }

//        @Override
//        public List<? extends org.netbeans.modules.csl.api.Error> getDiagnostics() {
//            throw new UnsupportedOperationException("Not supported yet."); // Generated from nbfs://nbhost/SystemFileSystem/Templates/Classes/Code/GeneratedMethodBody
//        }
    }

    /**
     * Einfache Fehler-Implementierung mit optionaler Zeilen- und
     * Spalteninformation.
     */
    private class SimpleError implements Error {

        private final String description;
        private final int line;
        private final int column;

        SimpleError(String description) {
            this(description, -1, -1);
        }

        SimpleError(String description, int line, int column) {
            this.description = description;
            this.line = line;
            this.column = column;
        }

        @Override
        public String getKey() {
            return null;
        }

        public int getLine() {
            return line;
        }

        @Override
        public int getStartPosition() {
            return -1;
        }

        @Override
        public int getEndPosition() {
            return -1;
        }

        @Override
        public String getDescription() {
            return description;
        }

        @Override
        public Severity getSeverity() {
            return Severity.ERROR;
        }

//        public javax.swing.text.PositionBounds getBounds() {
//            return null;
//        }
        @Override
        public String getDisplayName() {
            return description;
        }

        @Override
        public FileObject getFile() {
            return snapshot != null ? snapshot.getSource().getFileObject() : null;
        }

        @Override
        public boolean isLineError() {
            return line >= 0;
        }

        @Override
        public Object[] getParameters() {
            return new Object[0];
        }
    }
}
