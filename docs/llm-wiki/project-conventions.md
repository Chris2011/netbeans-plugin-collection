---
title: Project conventions
sources: [settings.gradle, gradle/nbm-module.gradle, .github/workflows/plugins.yml]
updated: 2026-12-26
---

# Project conventions

## Where code belongs

| Folder | Holds |
| --- | --- |
| `<category>/<plugin>/` | One plugin with everything that is its own: sources, tests, README, screenshots |
| `common/nb-common-utils/` | Shared code without UI |
| `common/nb-common-ui/` | Shared Swing code; may use the utils |
| `common/nb-common-scratch/` | Scratch files: create one, show them all; needs the UI module |
| `common/nb-common-outline/` | The small picture of a file beside its editor; apart, as it needs APIs of the editor |
| `gradle/` | The build all plugins share |

- A plugin never uses another plugin: each must install alone.
- Look in `common/` before you write a helper. Move code there when a second plugin needs it, not before.
- `common/` knows no plugin. A change there releases every plugin that contains it, so keep its API stable.
- Use it with `implementation project(':nb-common-utils')`. Its classes are packed into the plugin's own jar, so nothing else has to be installed. Name each common module you need, also the utils behind the UI module: only direct dependencies are packed.
- Inside a plugin: package by feature (`connection`, `explorer`, `transfer` in `ftp-client`), not by layer (`panels`, `listeners`, `utils`).

## Build files

- A plugin's `build.gradle` holds its data, its dependencies and what only it needs. Anything a second plugin would copy goes to `gradle/nbm-module.gradle`.
- Libraries that a plugin brings along are `embed`, NetBeans APIs `implementation`.
- Never repeat the metadata in the manifest: `src/main/nbm/manifest.mf` uses the placeholders.
- `moduleName` is the identity of the plugin. Changed after a release, NetBeans treats it as another plugin.

## Versions

- Raise `baseVersion` (X.Y.Z) by hand: fix, feature, break. The build adds the time.
- Never lower it: NetBeans offers no update to a lower version.
- `X.Y.Z-yyyyMMddHHmmss` is for files and tags. NetBeans refuses the dash and numbers above the range of an int, so the module version is `X.Y.Z.yyyyMMdd.HHmmss`.

## Secrets

Never in the repository. `ftp-client` reads its Google client from Gradle properties or the environment (`remote/ftp-client/build.gradle`).
