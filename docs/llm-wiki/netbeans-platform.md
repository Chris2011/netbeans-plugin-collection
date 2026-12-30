---
title: NetBeans Platform
sources: [gradle/nbm-module.gradle, remote/ftp-client/build.gradle, https://bits.netbeans.org/dev/javadoc/]
updated: 2026-12-30
---

# NetBeans Platform

- Register with annotations (`@ActionRegistration`, `@OptionsPanelController`, `@ServiceProvider`, `@TopComponent.Description`), not by hand in `layer.xml`. Use the layer only where no annotation exists.
- The shared build takes the processors of the annotations from the APIs in `dependencies`; nothing to add in `build.gradle`. No `META-INF/generated-layer.xml` in the jar means that nothing is registered, and no error says so.
- Every API module the code uses stands in the `dependencies` of `build.gradle`. The shared build writes them as `OpenIDE-Module-Module-Dependencies`, each at least in the version compiled against. A class that only comes in through another API compiles, but is a `NoClassDefFoundError` at run time.
- A list in `src/main/nbm/manifest.mf` replaces the generated one. Write one only to allow older versions than the one compiled against, and start the plugin in a current NetBeans: for very low versions (`org.netbeans.modules.editor/3 > 1.0`) it adds modules that no longer exist, and the plugin does not install.
- An OSGi bundle of the IDE, such as JGit, is not in the generated list. Such a plugin writes the whole list by hand, one module per line (`vcs/gitlogbeans/src/main/nbm/manifest.mf`): Gradle refuses a manifest line above 512 bytes.
- Compile against the oldest NetBeans the plugin supports, as `ftp-client` does with `moduleNetbeansVersion`.
- NetBeans APIs are never packed into the module: a second copy replaces the IDE's own services. Libraries go in with `embed` (`remote/ftp-client/build.gradle`) or as jars next to the module (`ide/vscode-look/build.gradle`).
- A dependency that only comes in through another one compiles, but fails in the IDE with `NoClassDefFoundError`. Each NetBeans module whose classes you import needs its own line in `build.gradle`; packages such as `org.openide.cookies` are spread over several.
- A language server goes in with `LanguageServerProvider` (`org-netbeans-modules-lsp-client`, `languages/DotNetCore-for-NetBeans`). Its colors need `mod-<token type>` entries in the font colors of the MIME type, or they stay invisible.
- The LSP client of NetBeans only shows what a server sends by itself. Diagnostics a server gives on request (LSP 3.17) and `client/registerCapability` need a stream in between: `ServerConnection` in DotNetCore-for-NetBeans asks, answers and passes the result on, also to Action Items. Own questions need an id of their own each time: csharp-ls ends when two open ones share it.
- A MIME type needs an `EditorKit` of its own (`NbEditorKit` with `@MimeRegistration`, as `CSharpEditorKit`). Without one the file opens with the plain text kit: grammar colors still work, but folds, hints, comment actions and everything else that the editor looks up by MIME type stay away.
- A debugger that speaks the Debug Adapter Protocol needs little code: `@RegisterDAPDebugger(mimeType = ...)` on a package for the breakpoints, `DAPConfiguration` to start (`org.netbeans.modules.lsp.client.debugger.api`, since RELEASE250). See `debug/` in DotNetCore-for-NetBeans.
- A preview must not run what it shows: XAML, HTML and the like can call code. Allow what draws, instead of forbidding what is known to be bad, and test it against attacks (`XamlFilter.cs`, `DesignerProcessTest`).
- A `MIMEResolver` in Java is asked only when no declared one knows the file: XML files never reach it. To take some files of a known type, register a loader before the usual one (`mobile/android-support`, `LayoutLoader`).
- An open multiview editor reads its `preferredID` from its layer file each time. When that file goes (a TextMate language removed, a module switched off), every window change and even closing it fails with "preferredID attribute not specified for null". Close such editors before the file goes and open their files again after it (`ide/vscode-look`, `LanguageEditors`).
- `EditorCookie.Observable` tells about opened panes from the thread that loads the text. Go to the event thread before touching the editor.
- `InstalledFileLocator` does not find the jar of a plugin of this collection by its code name, the file name has the version in it. Take the location of a class instead (`PreviewService` in `mobile/android-support`).
- Native code that can crash, such as a renderer, runs in a process of its own (`RenderProcess` in `mobile/android-support`).
- Public APIs only. Reflection or an implementation dependency breaks with the next release; if there is no other way, catch the failure and go on without the feature.
- Nothing slow at startup: no work in static blocks or `ModuleInstall.restored()`; use `WindowManager.invokeWhenUIReady` or `@OnShowing`, then a `RequestProcessor`.
- Undo in `uninstalled()`/`close()` what the module did to the running IDE.
- Texts through `@NbBundle.Messages` or `Bundle.properties`, a key only in one of them: a key in both stops the compiler. The build adds hand-written keys to the generated bundle.
- Settings through `NbPreferences.forModule`, passwords only through `Keyring`.
- Files of a project through `FileObject`, so that the IDE notices changes; status messages through `StatusDisplayer`.
- `ExternalExecutable` of `common/` takes the plain path of a command, without quotes around it. For a file that does not exist `run()` returns null instead of an exception: handle it, or the click does nothing.
- An embedded library that unpacks native files has to be tested in the JDK NetBeans runs on: since JDK 25 `File.delete` no longer deletes read-only files on Windows, which broke jSerialComm before 2.11.4.
