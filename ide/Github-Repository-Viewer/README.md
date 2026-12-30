# GitHub Repository Viewer

The GitHub repositories of any user or organization in a window of NetBeans, with their branches.
Open it with *Window › GitHub Repositories* or Ctrl+Alt+G Ctrl+Alt+R.

![The window with a user, repositories and branches](screenshots/repositories.png)

- **Add Users...**: one or more names, with commas between them. NetBeans remembers them.
- **Branches**: open a repository in the tree.
- **Context menu**: open the page in the browser, copy the clone URL, reload.
- **Token**: optional. With a [personal access token](https://github.com/settings/tokens) you see your private repositories,
  and GitHub allows more requests than 60 an hour. NetBeans keeps it in its keyring, never in a file of the plugin.

Not there yet: Bitbucket, tags, and cloning straight from the tree.

## Requirements

Apache NetBeans 27 or newer, running on JDK 17 or newer.

## Development

```
gradlew :Github-Repository-Viewer:build    # unit tests and NBM
```

## License

[MIT License](LICENSE)
