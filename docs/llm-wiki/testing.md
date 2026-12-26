---
title: Testing
sources: [gradle/nbm-module.gradle, remote/ftp-client/build.gradle, ide/vscode-look/build.gradle]
updated: 2026-12-26
---

# Testing

- `gradlew :<plugin>:build` must be green: tests and the NBM. A change in `common/` or `gradle/`: `gradlew build`.
- New logic with a branch, a loop or a parser gets a test. A bug fix starts with a test that fails.
- Test behaviour through the API of the class, not its private parts. If that needs a window, the logic sits in the wrong class.
- JUnit 4, `TemporaryFolder` for files, real servers on `127.0.0.1` instead of mocks (`EmbeddedFtpServer` in the tests of `ftp-client`).
- No `Thread.sleep` to wait for a result: wait for the condition, with a limit.
- Tests that touch Swing run on the event thread. CI has a virtual display (xvfb), so they need no headless mode.
- Every form opens without the IDE: `remote/ftp-client/src/test/java/io/github/chris2011/netbeans/plugins/ftp/client/FormsDesignTimeTest.java`.
- End-to-end runs are not part of `build`: `gradlew :ftp-client:e2e`, `gradlew :vscode-look:e2e`. Run them when you change a flow they cover; they open windows.
- For a change you can see, start the IDE: `gradlew :<plugin>:run`. Look at it in a light and a dark theme.
- Say what you did not check.
