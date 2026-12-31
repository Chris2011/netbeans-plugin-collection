# NetBeans Plugin Collection – working rules

Monorepo of independent NetBeans plugins. Each plugin builds, installs and is released on its own; shared code is in `common/`.
Stack: Java 17 (bytecode), Swing with NetBeans GUI Builder forms, NetBeans Platform APIs, Gradle 8.5, JUnit 4.
Code rules: **[docs/llm-wiki/](docs/llm-wiki/README.md)** – read the pages the task touches before writing code (skill `llm-wiki`).

## Fixed rules

- Never commit to `main` or push to it. Every change starts from the current `main` on a branch `feat/<plugin, short>-<what>`, is tested, and goes to `main` through a pull request that the maintainer reviews and merges. Short names and steps: [CONTRIBUTING.md](CONTRIBUTING.md#branch-and-pull-request).
- Commit size: about 10 files or 400 changed lines (added + deleted) per commit, whichever comes first; new files, tests and docs count. What belongs together may go up to 12 files, never more. Split larger work into commits that each build, with an exact file list instead of `git add -A`. Count with `git diff --numstat` and `git status --short` first; if something cannot be split, ask.
- Pull request size: at most 10 files and 400 changed lines in total, also from forks. Only files deleted as a whole do not count. `.github/workflows/pull-request-size.yml` closes a larger one.
- Importing an existing plugin repository with its history (`git subtree add`) is the one exception; the maintainer does it directly on `main`.
- UI is a Matisse form: a `.form` next to its `.java`. Never edit the generated blocks by hand, never build a static layout in code ([Swing UI](docs/llm-wiki/swing-ui.md)).
- Small files: about 300 lines, a new class never above 400. A larger existing class must not grow; split it by job when you change it.
- Nothing slow on the event thread, nothing Swing off it.
- A plugin never depends on another plugin. Code that several plugins need goes to `common/`.
- One plugin per commit where possible; subject always `type(project): text`, with the folder name of every project it changes: `fix(ftp-client): …`, `collection` for files outside of them. `.githooks/commit-msg` refuses anything else.
- Everything in the repository is English. User texts live in `Bundle.properties`.
- Every plugin has its own `README.md`, for users.

## Checks before a commit

```
gradlew :<plugin>:build
node .claude/skills/llm-wiki/lint.mjs
```

Learned a rule the hard way → wiki page + `docs/llm-wiki/log.md`.
