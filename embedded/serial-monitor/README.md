# Serial Monitor for NetBeans

Shows what a board sends over a serial or USB port, and sends text to it. Open it with *Window › Tools › Serial Monitor*.

![The Serial Monitor window](screenshots/serial-monitor.png)

- **Plug and play**: a board that you plug in connects by itself. When you unplug it, the window says so, and connects again when it is back.
- **Send**: type into the field and press Enter. *CR* and *LF* choose the line end that is added.
- **Settings**: port, baud rate, flow control, data bits, parity and stop bits. The list of ports follows what is plugged in.
- **Disconnect** releases the port for another program, for example for an upload. *Reconnect* takes it back.

## Requirements

Apache NetBeans 27 or newer, running on JDK 17 or newer. Windows, Linux or macOS.
On Linux your user needs access to the port, usually through the group `dialout`.

## Development

```
gradlew :serial-monitor:build    # unit tests and NBM
```

## License

[MIT License](LICENSE). Based on the Serial Monitor by Grzegorz Hołdys, now with [jSerialComm](https://fazecast.github.io/jSerialComm/).
