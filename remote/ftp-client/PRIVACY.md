# Privacy Policy – NetBeans FTP Client

*Last updated: 2026-12-09*

The NetBeans FTP Client is a free, open-source plugin for the NetBeans IDE. It runs entirely on your own computer.
There is no server operated by the developer, no account with the developer, no analytics and no tracking.

## Google Drive

When you connect a Google Drive account, the plugin asks Google for access to your Drive
(`https://www.googleapis.com/auth/drive`) so that you can browse, open, upload, download, rename, move and delete
your files from within the IDE.

- Your files and file metadata are transferred **only between your computer and Google**. They are never sent to the
  developer or to any third party.
- The access token Google issues after your login is stored **only on your computer**
  (`~/.netbeans-ftp-client/tokens`). Deleting this folder or revoking access at
  <https://myaccount.google.com/permissions> removes the plugin's access.
- Google user data is used only to provide these file operations to you. It is not used for advertising, not sold,
  not transferred to others and not used to train AI models.

The use of information received from Google APIs adheres to the
[Google API Services User Data Policy](https://developers.google.com/terms/api-services-user-data-policy),
including the Limited Use requirements.

## Other servers (FTP, FTPS, SFTP, WebDAV, SMB)

Connection settings are stored only on your computer (`~/.netbeans/ftp-client/connections.json`). Passwords are not
stored in plain text. Data is exchanged only between your computer and the servers you configure.

## Contact

Questions: open an issue at <https://github.com/Chris2011/netbeans-plugin-collection/issues>.

---

# Datenschutzerklärung – NetBeans FTP Client

Das Plugin läuft vollständig auf deinem Rechner. Es gibt keinen Server des Entwicklers, kein Konto beim Entwickler,
keine Analyse und kein Tracking.

**Google Drive:** Das Plugin erhält Zugriff auf dein Google Drive, damit du deine Dateien in der IDE bearbeiten kannst.
Dateien und Zugriffstoken werden nur zwischen deinem Rechner und Google übertragen bzw. nur lokal gespeichert
(`~/.netbeans-ftp-client/tokens`) und nie an den Entwickler oder Dritte weitergegeben. Den Zugriff kannst du jederzeit
unter <https://myaccount.google.com/permissions> widerrufen. Die Nutzung von Daten aus Google-APIs folgt der
[Google API Services User Data Policy](https://developers.google.com/terms/api-services-user-data-policy)
einschließlich der Anforderungen zur eingeschränkten Nutzung (Limited Use).

**Andere Server:** Verbindungsdaten liegen nur lokal (`~/.netbeans/ftp-client/connections.json`), Passwörter nicht im
Klartext. Daten werden nur mit den von dir eingetragenen Servern ausgetauscht.
