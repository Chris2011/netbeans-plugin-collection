# PlatformIO for NetBeans

Creates, builds and uploads [PlatformIO](https://platformio.org) projects for Arduino, ESP32 and about 1,700 other boards.

![New project with platform, board, framework and example](screenshots/new-project.png)

- **New project**: *File › New Project › PlatformIO*. The boards come from the PlatformIO command and are loaded when the IDE starts.
- **Arduino examples**: the 81 built-in examples of the Arduino IDE are in the plugin. Choose one in the wizard and start with it.
- **Open project**: every folder with a `platformio.ini` is a project.
- **Build, Clean, Clean and Build** work as with any other project. **Run** uploads to the board.
- **Highlighting**: `.ino` files open as C++.

To see what a board sends, and to send something to it, install the [Serial Monitor](../serial-monitor/README.md) too.

## Requirements

- Apache NetBeans 27 or newer, running on JDK 17 or newer.
- [PlatformIO Core](https://docs.platformio.org/en/latest/core/installation/index.html). The plugin looks in `~/.platformio` and in the `PATH`.
  If it is somewhere else, set it in *Tools › Options › PlatformIO*.

The first build for a platform takes longer, because PlatformIO downloads the compiler for it.

## Known limits

- The Serial Monitor keeps the port open. Press *Disconnect* there before an upload to the same port.
- A project cannot be renamed or deleted from the IDE yet, and compiler errors are not links.

## Development

```
gradlew :nbpio:build    # unit tests and NBM
```

## License

[MIT License](LICENSE). The Arduino examples are in the public domain ([CC0](https://github.com/arduino/arduino-examples)).
