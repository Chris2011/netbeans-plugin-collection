---
title: NetBeans Platform
sources: [gradle/nbm-module.gradle, remote/ftp-client/build.gradle, https://bits.netbeans.org/dev/javadoc/]
updated: 2026-12-26
---

# NetBeans Platform

- Register with annotations (`@ActionRegistration`, `@OptionsPanelController`, `@ServiceProvider`, `@TopComponent.Description`), not by hand in `layer.xml`. Use the layer only where no annotation exists.
- The annotation needs its processor: add the API also as `annotationProcessor` in `build.gradle`, or the registration is missing without an error.
- Every API module the code uses stands in `OpenIDE-Module-Module-Dependencies` of `src/main/nbm/manifest.mf` with the lowest version that has what you call. It compiles without; at run time it is a `NoClassDefFoundError`.
- Compile against the oldest NetBeans the plugin supports, as `ftp-client` does with `moduleNetbeansVersion`.
- NetBeans APIs are never packed into the module: a second copy replaces the IDE's own services. Libraries go in with `embed` (`remote/ftp-client/build.gradle`) or as jars next to the module (`ide/vscode-look/build.gradle`).
- Public APIs only. Reflection or an implementation dependency breaks with the next release; if there is no other way, catch the failure and go on without the feature.
- Nothing slow at startup: no work in static blocks or `ModuleInstall.restored()`; use `WindowManager.invokeWhenUIReady` or `@OnShowing`, then a `RequestProcessor`.
- Undo in `uninstalled()`/`close()` what the module did to the running IDE.
- Texts through `@NbBundle.Messages` or `Bundle.properties`. The build adds hand-written keys to the generated bundle; a key in both places takes the value of the annotation.
- Settings through `NbPreferences.forModule`, passwords only through `Keyring`.
- Files of a project through `FileObject`, so that the IDE notices changes; status messages through `StatusDisplayer`.
