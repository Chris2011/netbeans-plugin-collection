# Contributing

## Size of a pull request

A pull request changes **at most 10 files and at most 400 lines** (added + deleted). Tests, documentation and new files count
too. A larger one is closed automatically, no matter where it comes from.

Split larger work into several pull requests that each build and work on their own. To count before you open one:

```
git fetch https://github.com/Chris2011/netbeans-vscode-look.git main
git diff --shortstat FETCH_HEAD...HEAD
```

The same limit holds for every commit.
