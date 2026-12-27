# Inline Schema Detection - Test Examples

Diese Beispieldateien demonstrieren die neue Inline-Schema-Erkennungsfunktion des NetBeans JSON Schema Plugins.

## Übersicht

Das Plugin unterstützt jetzt das Lesen von Schema-Deklarationen direkt aus JSON- und YAML-Dateien, sowohl für Remote-URLs als auch für lokale Dateipfade.

## JSON-Dateien

### `$schema` Property

JSON-Dateien können ein `$schema` Property im Root-Objekt enthalten:

```json
{
  "$schema": "https://json.schemastore.org/package.json",
  "name": "my-package",
  ...
}
```

#### Unterstützte Formate:

1. **Remote URL**: `"$schema": "https://json.schemastore.org/package.json"`
2. **Lokaler absoluter Pfad**: `"$schema": "C:/path/to/schema.json"`
3. **Lokaler relativer Pfad**: `"$schema": "./local-schema.json"`

### Beispieldateien:

- `test-with-remote-schema.json` - Verwendet eine Remote-Schema-URL
- `test-with-local-schema.json` - Verwendet einen relativen lokalen Pfad
- `local-schema.json` - Ein lokales Schema-Beispiel

## YAML-Dateien

### `yaml-language-server` Kommentar

YAML-Dateien können einen speziellen Kommentar am Anfang der Datei enthalten:

```yaml
# yaml-language-server: $schema=https://example.com/schema.json
name: Example
version: 1.0.0
```

### `$schema` Property (Alternative)

YAML-Dateien können auch ein `$schema` Property haben:

```yaml
$schema: https://json.schemastore.org/github-workflow.json
name: Example Workflow
on: [push]
```

#### Unterstützte Formate:

1. **Remote URL**: `# yaml-language-server: $schema=https://example.com/schema.json`
2. **Lokaler absoluter Pfad**: `# yaml-language-server: $schema=C:/path/to/schema.json`
3. **Lokaler relativer Pfad**: `# yaml-language-server: $schema=./local-schema.json`

### Beispieldateien:

- `test-yaml-with-remote-schema.yaml` - Verwendet eine Remote-Schema-URL mit Kommentar
- `test-yaml-with-local-schema.yaml` - Verwendet einen relativen lokalen Pfad mit Kommentar
- `test-yaml-with-schema-property.yaml` - Verwendet die `$schema` Property-Syntax

## Schema-Prioritätsreihenfolge

Das Plugin verwendet folgende Prioritätsreihenfolge bei der Schema-Auswahl:

0. **Inline-Deklaration** (NEU!) - `$schema` in JSON, `yaml-language-server` in YAML
1. **Manuelle Zuordnung** - Über Plugin-Einstellungen
2. **FilenameMatcher** - Automatische Zuordnung basierend auf Dateinamen
3. **SchemaStore-Patterns** - Pattern-Matching aus schemastore.org Katalog

## Relative Pfad-Auflösung

Relative Pfade werden **relativ zur aktuellen Datei** aufgelöst:

```
project/
├── config/
│   ├── my-config.json  ($schema: ../schemas/config.schema.json)
│   └── settings.yaml   (# yaml-language-server: $schema=../schemas/settings.schema.json)
└── schemas/
    ├── config.schema.json
    └── settings.schema.json
```

## Verwendung

1. Öffnen Sie eine JSON- oder YAML-Datei in NetBeans
2. Fügen Sie eine Schema-Deklaration hinzu (siehe Beispiele oben)
3. Das Plugin erkennt automatisch das Schema und bietet:
   - Validierung in Echtzeit
   - Code-Vervollständigung
   - Dokumentation beim Hovern

## Hinweise

- Schema-Dateien müssen gültige JSON-Schema-Dateien sein
- Lokale Schema-Dateien müssen zum Zeitpunkt der Validierung existieren
- Remote-Schemas werden gecacht (24 Stunden Gültigkeit)
- YAML-Schema-Kommentare sollten in den ersten 10 Zeilen der Datei stehen
