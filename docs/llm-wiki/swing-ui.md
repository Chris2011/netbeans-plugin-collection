---
title: Swing UI
sources: [remote/ftp-client/src/main/java/io/github/chris2011/netbeans/plugins/ftp/client/connection/PasswordPanel.java, remote/ftp-client/src/test/java/io/github/chris2011/netbeans/plugins/ftp/client/FormsDesignTimeTest.java, https://docs.oracle.com/javase/tutorial/uiswing/concurrency/]
updated: 2026-12-26
---

# Swing UI

## Forms first: Matisse before UI in code

- Every panel, dialog content and window with a fixed layout is a GUI Builder form: `Name.form` next to `Name.java`, same name, `initComponents()` called in the constructor. The maintainer opens and changes it in the designer.
- Layout, texts, sizes and static properties belong in the form. The class holds behaviour only.
- `.form` and generated Java belong together: change both or neither. The blocks between `//GEN-BEGIN` and `//GEN-END` are written by NetBeans, which overwrites edits made by hand. An agent without the designer edits the `.form` XML and writes exactly the code the designer would generate.
- Special creation or setup goes into the form's *custom creation code* or *post-init code*, not after the fact into the generated block.
- A part that repeats is a small panel with a form of its own (`SettingRow` in `vscode-look`), used from the palette or added in a loop.
- UI in code is right only where the designer cannot help: custom painting, renderers that paint, a number of parts known only at run time. Say so in one line of the class comment.
- A panel must open in the designer: the constructor without arguments does no I/O and needs no running IDE. See the test in `remote/ftp-client/src/test/java/io/github/chris2011/netbeans/plugins/ftp/client/FormsDesignTimeTest.java`.

## Event thread

- Create and change components only on the event thread: `SwingUtilities.invokeLater` or `Mutex.EVENT`.
- Nothing slow on it: no disk, network, process, or `Thread.sleep`. Use a `RequestProcessor` of the class with a name, then return to the event thread with the result.
- When the result arrives, check that it is still wanted: the user may have closed the window or chosen something else.
- Long work shows progress and can be cancelled (`ProgressHandle`).
- No `invokeAndWait` while holding a lock: it deadlocks.

## Look and sizes

- No fixed colours, fonts or pixel positions: `UIManager.getColor`, a font derived from the component, layout managers. The IDE runs light, dark and scaled.
- Read them when painting or in `updateUI()`, not once in a constant: the user can switch the theme.
- Icons as SVG through `ImageUtilities`; it picks the `_dark` variant on its own.
- Custom painting: `paintComponent`, `super` first, a copy of the `Graphics` that you dispose.

## Listeners and life cycle

- Who adds a listener to something that lives longer (project, settings, `UIManager`) removes it again: `addNotify`/`removeNotify`, `componentOpened`/`componentClosed`, or `WeakListeners`. Otherwise every closed window stays in memory.
- Swing `Timer` for delays on the event thread; stop it in `removeNotify`.

## For everyone

- Everything works with the keyboard: tab order, mnemonics, `Enter`/`Escape` in dialogs.
- A label belongs to its field (`setLabelFor`, a property in the form). An icon-only button has a tooltip and an accessible name.
- State is never shown by colour alone.
- Dialogs through `DialogDescriptor` and `DialogDisplayer`, not `JOptionPane`, so they match the IDE and find their parent window.
