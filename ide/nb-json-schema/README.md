# NetBeans JSON Schema Plugin

Automatische JSON- und YAML-Schema-Validierung und Code-Completion für NetBeans.

## Features

### ✨ Automatische Schema-Erkennung
Das Plugin erkennt automatisch JSON- und YAML-Dateien anhand ihres Namens und wendet das passende Schema an:

- **package.json** - npm package schema
- **tsconfig.json** - TypeScript configuration
- **azure-pipelines.yml** - Azure DevOps Pipelines
- **.github/workflows/*.yml** - GitHub Actions
- **docker-compose.yml** - Docker Compose
- **appsettings.json** - .NET Configuration
- Und viele mehr...

### 🌐 SchemaStore.org Integration
Integriert den vollständigen Katalog von [schemastore.org](https://www.schemastore.org) mit über 700 JSON-Schemas:
- Automatischer Download und Caching
- Regelmäßige Updates (24h Cache)
- Pattern-basiertes Matching

### 💡 Intelligente Code-Completion
- **Property-Vorschläge** mit Beschreibungen
- **Enum-Werte** für konfigurierte Felder
- **Verschachtelte Properties** - Navigation durch komplexe Schemas
- **Boolean-Werte** bei entsprechendem Typ
- Funktioniert sowohl für JSON als auch YAML

### ✅ Schema-Validierung
- Echtzeit-Validierung während des Tippens
- Fehlerhervorhebung mit detaillierten Meldungen
- Unterstützung für JSON Schema Draft 4/7

## Installation

1. Build das Plugin:
   ```bash
   mvn clean package
   ```

2. Installiere das NBM in NetBeans:
   - Tools → Plugins → Downloaded → Add Plugins
   - Wähle `target/nbm/nb-json-schema-1.0.0.nbm`

## Verwendung

### Automatische Schema-Zuordnung

Das Plugin erkennt automatisch bekannte Dateien:

```json
// package.json - wird automatisch erkannt
{
  "name": "my-package",  // Code-Completion zeigt alle npm-Properties
  "version": "1.0.0",
  "scripts": {
    "test": "jest"  // Verschachtelte Properties werden unterstützt
  }
}
```

```yaml
# azure-pipelines.yml - wird automatisch erkannt
trigger:
  - main  # Code-Completion zeigt gültige Trigger-Optionen
stages:
  - stage: Build
    jobs:
      - job: BuildJob  # Intelligente Vorschläge für Jobs
```

### Manuelle Schema-Zuordnung

Falls eine Datei nicht automatisch erkannt wird, kannst du das Schema manuell zuordnen (Feature wird in zukünftigen Versionen über UI verfügbar sein).

### Unterstützte Dateitypen

#### JSON
- `application/json`
- `text/x-json`
- `text/package+x-json`
- `application/schema+json`

#### YAML
- `text/x-yaml`
- `application/x-yaml`
- `text/yaml`

## Architektur

### Komponenten

1. **FilenameMatcher** (`FilenameMatcher.java`)
   - Mappt Dateinamen zu Schema-URLs
   - Unterstützt exakte Namen und Pattern-Matching
   - Erweiterbar für benutzerdefinierte Mappings

2. **SchemaStoreClient** (`SchemaStoreClient.java`)
   - Lädt den Schema-Katalog von schemastore.org
   - Cached Schemas lokal (24h Gültigkeit)
   - Download-Manager für Schema-Dateien

3. **SchemaManager** (`SchemaManager.java`)
   - Zentrale Verwaltung aller Schemas
   - Priorisierung: Manuell → FilenameMatcher → SchemaStore Patterns
   - Projekt-bewusste Pfadauflösung

4. **JsonSchemaCompletionProvider** (`JsonSchemaCompletionProvider.java`)
   - Code-Completion für JSON-Dateien
   - Intelligente Pfad-Navigation durch Schemas
   - Property- und Enum-Vorschläge

5. **YamlSchemaCompletionProvider** (`YamlSchemaCompletionProvider.java`)
   - Code-Completion für YAML-Dateien
   - Einrückungs-basierte Hierarchie-Erkennung
   - Gleiche Features wie JSON-Provider

6. **JsonPathResolver** (`JsonPathResolver.java`)
   - Ermittelt JSON-Pfad an Cursor-Position
   - Navigiert durch Schema-Struktur
   - Extrahiert Properties, Enums und Beschreibungen

7. **JsonSchemaParser** (`JsonSchemaParser.java`)
   - Echtzeit-Validierung mit Jackson + Everit
   - Syntax- und Schema-Fehler
   - Integration in NetBeans Error-System

## Erweiterungen

### Neue Datei-Mappings hinzufügen

```java
// In FilenameMatcher.java - static block
EXACT_MATCHES.put("my-config.json", "https://example.com/schema.json");

// Pattern-basiert
PATTERN_MATCHES.put(
    Pattern.compile("^config\\..+\\.json$"),
    "https://example.com/config-schema.json"
);
```

### Zur Laufzeit registrieren

```java
FilenameMatcher.registerExactMatch("custom.json", "https://...");
FilenameMatcher.registerPatternMatch(Pattern.compile("..."), "https://...");
```

## Konfiguration

### Cache-Verzeichnis
Standard: `~/.netbeans/jsonschema/`

Kann über Preferences geändert werden:
```java
NbPreferences.forModule(SchemaManager.class)
    .put("cacheDir", "/custom/path");
```

### Cache leeren
```java
SchemaManager.getDefault().clearCache();
```

## Bekannte Dateiformate

Das Plugin unterstützt automatisch:

**Build Tools:**
- package.json, package-lock.json
- tsconfig.json, jsconfig.json
- webpack.config.json
- babel.config.json, .babelrc
- .eslintrc, .prettierrc

**CI/CD:**
- azure-pipelines.yml
- .gitlab-ci.yml
- .github/workflows/*.yml
- .travis.yml
- bitbucket-pipelines.yml

**Docker & Container:**
- docker-compose.yml
- Dockerfile

**.NET:**
- appsettings.json, appsettings.*.json
- launchSettings.json
- global.json

**VS Code:**
- settings.json, launch.json, tasks.json

## Technologie-Stack

- **Jackson** - JSON/YAML Parsing
- **Everit JSON Schema** - Schema-Validierung
- **NetBeans Platform APIs** - Editor-Integration
- **SchemaStore.org** - Schema-Katalog

## Lizenz

(Lizenz hier eintragen)

## Beitragen

Beiträge sind willkommen! Besonders:
- Neue Datei-Mappings
- Verbesserte YAML-Unterstützung
- UI für manuelle Schema-Zuordnung
- Tests

## Bekannte Einschränkungen

1. **YAML-Pfaderkennung** ist vereinfacht und basiert nur auf Einrückung
2. **Keine UI** für manuelle Schema-Zuordnung (geplant)
3. **Keine Unterstützung** für Schema-Referenzen ($ref) über mehrere Dateien

## Roadmap

- [ ] UI-Dialog für Schema-Auswahl
- [ ] Verbessertes YAML Path Resolving
- [ ] Schema-Referenzen ($ref) Support
- [ ] Quick-Fixes für Schema-Fehler
- [ ] Hover-Dokumentation
- [ ] Settings-Panel für Cache-Verwaltung
