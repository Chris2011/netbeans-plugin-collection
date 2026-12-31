# Contributing

## Build

JDK 17 to 21. `vscode-look` also needs a NetBeans installation, named in `gradle.properties` or with `-PnetbeansInstallDir=…`.
On Windows run `git config --global core.longpaths true` before you clone.

```
gradlew :ftp-client:build     # tests and NBM (<plugin>/build/nbm) of one plugin
gradlew :ftp-client:run       # starts NetBeans with only this plugin; :debug opens port 5005
gradlew build                 # all of them
```

## Branch and pull request

`main` always works, and nobody commits to it directly. For every change:

1. Start a branch from the current `main`: `feat/<plugin>-<what it does>`, as in `feat/dotnet-notebook-completion`. For
   anything else than a feature use the type of the commit: `fix/ftp-client-keep-port`.
2. Test it: `gradlew :<plugin>:build` is green, and what the user sees was tried in NetBeans.
3. Check the rules: the size below, the subjects of the commits, and the [wiki](docs/llm-wiki/README.md).
4. Open a pull request against `main`. Its title has the form of a commit subject; the text says what changed, how it was
   tested and what was not. The maintainer reviews it and merges it with a merge commit, which keeps commits and title.

One branch holds one plugin and one topic. Larger work becomes several pull requests, one after the other, each useful or
at least harmless on its own. Merging releases the plugin, so all but the last one have `[skip release]` in the title.

Short names of the plugins; all others use the name of their folder, in lower case:

| Folder | Short | Folder | Short |
| --- | --- | --- | --- |
| `android-support` | `android` | `nb-groups-module` | `groups` |
| `BPMN-Modeler` | `bpmn` | `nb-json-schema` | `json-schema` |
| `breadcrumb-explorer` | `breadcrumbs` | `nb-sshfs` | `sshfs` |
| `DotNetCore-for-NetBeans` | `dotnet` | `netbeans-textmate-languages` | `textmate` |
| `Github-Repository-Viewer` | `github-viewer` | `open-folder-as-project` | `open-folder` |
| `nb-codeoutline` | `codeoutline` | `run-npm-scripts` | `npm-scripts` |
| `nb-debugger-utils` | `debugger-utils` | `yeoman4netbeans` | `yeoman` |
| `NBShowMimeType` | `mimetype` | `nb-common-ui`, `nb-common-utils` | `common` |

What belongs to no plugin is `collection`.

## Size of a commit and a pull request

At most **10 files and 400 lines** (added + deleted). Tests, documentation and new files count; files deleted as a whole
do not. A larger pull request is closed automatically. Split the work into parts that each build. To count:

```
git diff --shortstat --diff-filter=d origin/main...HEAD
```

## Subject of a commit

`type(project): text`, as in `fix(ftp-client): keep the port`. The project is the name of the folder whose files change, with
several: `fix(ftp-client,nb-common-ui): …`. Files outside of a project (`gradle/`, `docs/`, `.github/`, …) are `collection`.
A hook refuses anything else and lists the names. Turn it on once per clone:

```
git config core.hooksPath .githooks
```

## Versions and releases

A plugin sets its version `X.Y.Z` as `baseVersion` in its `build.gradle`; the build adds the time in UTC:

| Where | Example |
| --- | --- |
| File, tag, release | `1.6.0-20261226143000` |
| Module version in NetBeans, which allows only numbers and dots | `1.6.0.20261226.143000` |

Every push to `main` releases the plugins it changed, and those that contain a changed `common/` module, with the tag
`<plugin>-v<version>`. The push that adds a plugin does
not release it. To release one by hand: *Actions › Plugins › Run workflow*. A change of the shared build tests all
plugins and releases none. With `[skip release]` in its last commit message a push releases nothing; the changes go out
with the next release of the plugin.

## Add a plugin

1. Create `<category>/<name>/` with `build.gradle`, `README.md`, `src/main/nbm/manifest.mf` and the sources. Copy the first
   and third from `editor/breadcrumb-explorer`; the head of `gradle/nbm-module.gradle` explains the values.
2. Add a line to the table in `README.md`, and the name to the plugin list of both forms in `.github/ISSUE_TEMPLATE/`.

The build, the release and the label `plugin: <name>` find the folder on their own.

An existing repository comes in with its history: `git subtree add --prefix=<category>/<name> <url> <branch>`.

## Code

The rules are in [docs/llm-wiki](docs/llm-wiki/README.md), for people as well as for agents.
