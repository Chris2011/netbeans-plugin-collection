# gitlogbeans

The Git log of a project in NetBeans: commit graph, branches and tags, the files of a commit and their diff.
Open it with *Team › Git Log*; it follows the selected project.

![Git log with commit graph, branches and changed files](screenshots/git-log-light.png)

- **Search** by message, author or hash. A click on a branch or tag shows only its commits.
- **Reflog**: the checkbox *Show Reflog* adds stashes and the commits HEAD was on.
- **Files of a commit**: a double-click opens the file in the diff tool of NetBeans.
- **Context menu of a commit**: checkout, new branch, new tag, cherry-pick, revert, reset (soft, mixed, hard).
- **Context menu of a branch or tag**: checkout, new branch, new tag, delete branch, undo the last commit.

| Git actions of a commit | Diff of a file |
| --- | --- |
| ![Context menu of a commit, dark](screenshots/git-log-dark.png) | ![Diff of a commit](screenshots/diff.png) |

## Requirements

Apache NetBeans 27 or newer, running on JDK 17 or newer.

## Development

```
gradlew :gitlogbeans:build    # unit tests and NBM
gradlew :gitlogbeans:e2e      # opens the real window on a real repository, needs a display
```

## License

[Apache License 2.0](LICENSE)
