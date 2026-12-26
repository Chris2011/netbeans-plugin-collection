# FTP Client for NetBeans

A powerful multi-protocol remote file browser plugin for Apache NetBeans IDE. Browse, edit and manage files on remote servers directly from your IDE with support for FTP, SFTP, WebDAV, SMB/CIFS, and Google Drive.

![NetBeans](https://img.shields.io/badge/NetBeans-13.0+-blue?logo=apache-netbeans-ide)
![Java](https://img.shields.io/badge/Java-17+-orange?logo=openjdk)
![License](https://img.shields.io/badge/License-Apache%202.0-green)

---

## Features

### Multi-Protocol Support

| Protocol | Port | Library | Status |
|----------|------|---------|--------|
| FTP | 21 | Apache Commons Net | Fully implemented |
| FTPS (FTP over TLS) | 21 | Apache Commons Net | Fully implemented |
| SFTP (SSH) | 22 | JSch | Fully implemented |
| WebDAV (HTTP) | 80 | Sardine | Fully implemented |
| WebDAV (HTTPS) | 443 | Sardine | Fully implemented |
| SMB/CIFS | 445 | SMBJ | Fully implemented |
| Google Drive | OAuth2 | Google Drive API v3 | Fully implemented |

### Dual View Modes

Switch between both views at any time:

![Switching views](screenshots/switch-view.gif)

#### Miller Columns View
macOS Finder-style column browser for intuitive hierarchical navigation:
- Multiple synchronized columns (220px each)
- Horizontal mouse wheel scrolling
- Keyboard navigation (arrow keys, Enter, Escape)
- Automatic column creation when navigating directories

![Miller Columns View](screenshots/miller-columns.png)

#### Tree View
Traditional hierarchical tree with file details table:
- Split-pane layout: tree navigation on left, file details on right
- Sortable columns: Name, Size, Modified Date, Permissions, Owner
- File type icons based on extension
- Double-click to open files in editor

![Tree View](screenshots/tree-view.png)

### Connection Management

- **Persistent connections** - Saved to `~/.netbeans/ftp-client/connections.json`
- **Secure password storage** - SHA-256 hashing with random salt
- **Connection dialog** - Modern UI inspired by Cyberduck
- **Services tab integration** - Manage connections from NetBeans Services window
- **Visual status indicators** - Green/gray icons for connected/disconnected state

<img src="screenshots/connection-dialog.png" alt="New connection" width="418">

<img src="screenshots/services.png" alt="Connections in the Services window" width="412">

### File Operations

- **Browse** - Navigate remote directory structures
- **Open** - Download and open files in NetBeans editor
- **Auto-save** - Automatically upload changes when you save edited files
- **Progress indicators** - Visual feedback during file transfers
- **Upload files and folders** - Toolbar button "Upload …" or context menu; cancellable, with progress
- **Resume interrupted folder uploads** - If the target already exists, a Cyberduck-like comparison tree
  shows which files/folders are missing, incomplete or already transferred. Missing and incomplete
  entries are pre-selected and can be (de)selected with check boxes. Folders are compared in the
  background; expanded folders are compared first. Incomplete files can be continued (append) on
  FTP/FTPS, SFTP and SMB.
- **Pack / unpack on the server** - Context menu "Packen …" (zip, tar.gz, tar.bz2, tar.xz, tar) and
  "Entpacken" (zip, tar.*, gz, bz2, xz, 7z, rar).
  - SFTP: runs the tools on the server via SSH (tool must be installed).
  - FTP/WebDAV without SSH: optional PHP helper. Configure "Web-Adresse" (e.g. `https://example.com`) and
    the matching server folder (e.g. `/example.com`) under Edit Connection → Erweiterte Optionen. The plugin
    uploads a one-shot PHP script with a random name, calls it with a one-time token over HTTP(S) and deletes
    it again (the script also deletes itself and expires after 10 minutes). Supports zip, tar, tar.gz, tar.bz2
    (pack) and zip, tar, tar.gz/tgz, tar.bz2, gz (unpack); requires PHP with the zip/phar extensions.
- **Server error messages** - Every failure shows the reply of the server (FTP reply code/text,
  SFTP status, HTTP status, SMB NT status, Google API message).

### Protocol-Specific Features

#### FTP/FTPS
- Passive and Active mode support
- Binary transfer mode
- Explicit TLS for FTPS

#### SFTP
- SSH key authentication support
- Known hosts verification (`~/.ssh/known_hosts`)
- Password and keyboard-interactive authentication

#### SMB/CIFS
- Windows network share support
- Synology NAS compatibility
- Auto-discovery of common shares (home, public, data)
- Domain authentication

#### Google Drive
- OAuth2 browser-based authentication
- Full drive access
- Token caching for seamless reconnection
- Release builds contain a built-in OAuth client: users just click *Connect* and log in in the browser
- Optionally an own OAuth client per connection (*Advanced options*), e.g. if Google's limit of 100 users for
  unverified apps is reached

**Built-in client (maintainers):** the OAuth client is never stored in this repository. Put it into
`~/.gradle/gradle.properties` (or the environment variables `GOOGLE_CLIENT_ID` / `GOOGLE_CLIENT_SECRET`):

```properties
googleClientId=<client id>.apps.googleusercontent.com
googleClientSecret=<client secret>
```

The build writes it to `build/generated/google-oauth/` and into the module JAR. Builds without it ask the user for an
own client.

**Own client / setting up the built-in one (once):**

1. Open the [Google Cloud Console](https://console.cloud.google.com/) and create a project.
2. *APIs & Services* → enable the **Google Drive API**.
3. *Google Auth Platform* → configure the consent screen: user type **External**, add your Google account as **test user**.
4. *Clients* → create an OAuth client of type **Desktop app**.
5. Enter its **Client ID** and **Client secret** in the connection dialog (protocol Google Drive, *Advanced options*)
   or, for the built-in client, in `~/.gradle/gradle.properties`.

While the app is in *Testing* status Google lets the login expire after 7 days. Publishing it ("In production") without
verification removes that limit; the browser then shows an "unverified app" warning that you can skip for your own app.
See the [privacy policy](PRIVACY.md).
The client secret is stored in `~/.netbeans/ftp-client/connections.json` (Google does not treat desktop client secrets as
confidential).

---

## More Screenshots

**Context menu:**

![Context menu](screenshots/context-menu.png)

**Upload comparison** - missing and incomplete files are preselected when an upload is repeated:

![Upload comparison](screenshots/upload-comparison.png)

**Pack files on the server:**

<img src="screenshots/pack-dialog.png" alt="Pack dialog" width="397">

**Google Drive connection:**

<img src="screenshots/google-drive-dialog.png" alt="Google Drive connection" width="363">

---

## Installation

### From NBM File

1. Download the latest `.nbm` file from [Releases](https://github.com/Chris2011/netbeans-plugin-collection/releases?q=ftp-client)
2. In NetBeans: `Tools` > `Plugins` > `Downloaded` > `Add Plugins...`
3. Select the downloaded `.nbm` file
4. Click `Install` and follow the wizard

### Build from Source

```bash
git clone https://github.com/Chris2011/netbeans-plugin-collection.git
cd netbeans-plugin-collection
./gradlew :ftp-client:build
# the NBM file is in remote/ftp-client/build/nbm
```

### End-to-End Tests

`src/e2e` contains end-to-end scenarios. Jemmy (the NetBeans GUI test library) drives the real Swing UI with
synthetic events (the real mouse and keyboard are not used, so don't click into the windows while it runs).
All servers run on `127.0.0.1` with throw-away credentials, and `user.home` points to a temporary folder, so your
own connections are never touched. The scenarios are not part of `build`/`check`.

```bash
# from the repository root: all scenarios, windows visible, short pause after each action
./gradlew :ftp-client:e2e

# a single scenario, slower
./gradlew :ftp-client:e2eExplorer -Pe2ePause=1500

# in the background (windows off screen, no pauses)
./gradlew :ftp-client:e2e -Pe2eHidden --continue
```

| Task | What it covers | Needs |
|------|----------------|-------|
| `e2eExplorer` | Connect, hidden files, navigation with umlauts, drag out without blocking the UI (EDT monitor), upload comparison with resume, delete, tree view | - |
| `e2eSftp` | Host key dialog, umlauts, resume, rename, errors, separate transfer connection, wrong password | - |
| `e2eSshArchive` | Pack/unpack through SSH commands, missing `zip`, server error output | bash without `zip` (Git Bash), `-Pe2eBash=...` |
| `e2eWebDav` | Base path, special characters, MOVE, recursive delete, 404, 401 | Apache httpd with mod_dav (XAMPP layout), `-Pe2eApache=...` |
| `e2ePhpHelper` | PHP helper: zip, tar.gz, gz, zip slip, missing zip extension, wrong web root | `php`, `-Pe2ePhp=...` |

A scenario whose external program is missing is skipped. Output and work folders: `build/e2e/<task>/`.

---

## Usage

### Adding a Connection

1. Open the **Services** tab in NetBeans (`Window` > `Services`)
2. Right-click on **FTP Client** > **Add Connection**
3. Fill in connection details:
   - Protocol (FTP, SFTP, WebDAV, SMB, Google Drive)
   - Host/Server address
   - Port (auto-populated based on protocol)
   - Username and Password
4. Click **Connect**

### Browsing Files

1. Double-click a saved connection or right-click > **Connect and Open**
2. Use the toolbar to switch between **Miller Columns** and **Tree View**
3. Navigate directories by clicking folders
4. Double-click files to open them in the editor

### Editing Remote Files

1. Double-click a file to open it
2. Edit the file in NetBeans
3. Save the file (`Ctrl+S`) - changes are automatically uploaded

---

## Requirements

- **NetBeans IDE** 12.5 or later (running on JDK 17+)
- **Java** 17 or later

---

## Dependencies

| Library | Version | Purpose |
|---------|---------|---------|
| Apache Commons Net | 3.10.0 | FTP/FTPS client |
| JSch | 0.2.18 | SFTP/SSH client |
| Sardine | 5.12 | WebDAV client |
| SMBJ | 0.11.5 | SMB/CIFS client |
| Google Drive API | v3 | Google Drive integration |
| BouncyCastle | 1.70 | Cryptography for SMB |

---

## Architecture

```
io.github.chris2011.netbeans.plugins.ftp.client
├── RemoteClient.java          # Common interface for all protocols
├── RemoteClientFactory.java   # Factory for creating protocol clients
├── FtpClient.java             # Singleton client wrapper
├── BaseFtpClient.java         # FTP/FTPS implementation
├── SftpClient.java            # SFTP implementation
├── WebDavClient.java          # WebDAV implementation
├── SmbClient.java             # SMB/CIFS implementation
├── GoogleDriveClient.java     # Google Drive implementation
├── FtpConnection.java         # Connection configuration model
├── FtpConnectionManager.java  # Persistent connection storage
├── FtpConnectionDialog.java   # Connection setup UI
├── FtpExplorerTopComponent.java  # Main explorer window
├── MillerColumnsPanel.java    # Miller columns view
├── FtpTreePanel.java          # Tree view with details table
├── FtpFile.java               # Remote file model
├── FtpFileOpener.java         # File download/open handler
└── FtpIcons.java              # Icon management
```

---

## Roadmap

Features planned for future releases:

- [ ] Amazon S3 support
- [ ] Dropbox integration
- [ ] OneDrive support
- [ ] File upload from local filesystem
- [ ] Directory creation
- [ ] File/folder deletion
- [ ] Rename operations
- [ ] Drag-and-drop file transfer
- [ ] Batch operations
- [ ] Bookmark support
- [ ] Connection profiles import/export

---

## Contributing

Contributions are welcome! Please feel free to submit a Pull Request.

1. Fork the repository
2. Create your feature branch (`git checkout -b feature/amazing-feature`)
3. Commit your changes (`git commit -m 'Add some amazing feature'`)
4. Push to the branch (`git push origin feature/amazing-feature`)
5. Open a Pull Request

---

## License

This project is licensed under the Apache License 2.0 - see the [LICENSE](LICENSE) file for details.

---

## Acknowledgments

- Inspired by [Cyberduck](https://cyberduck.io/) and [FileZilla](https://filezilla-project.org/)
- Built with [Apache NetBeans Platform](https://netbeans.apache.org/)
- Icons from the NetBeans Platform icon set

---

## Author

**Chris2011** - [GitHub](https://github.com/Chris2011)

---

*Made with passion for the NetBeans community*
