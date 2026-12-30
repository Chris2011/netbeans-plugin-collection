# Android Support

Android in Apache NetBeans: a layout editor with a real preview, emulators, and the files on your devices. Everything is in the
menu *Android*.

![A layout beside its design](screenshots/layout-editor.png)

## Layout editor

Open any XML file in `res/layout`, `res/layout-land` and the like. *Source*, *Split* and *Design* above the editor show the text,
the design, or both. The design is drawn by the renderer of Android Studio, so it looks as on a device.

- Click a view in the picture to find it in the text; move the caret and the picture shows the view.
- Double-click a view in the palette, or drag it into the picture, to insert it. *Delete* removes the selected view.
- Change attributes in the table; an empty value removes the attribute. The last row takes a new one.
- Choose phone, foldable or tablet, landscape, night and the zoom.

The first time, *Download...* gets the renderer from Google and Maven Central: about 180 MB, into your NetBeans user directory.

*Load Libraries* asks Gradle for the libraries of your app. Only with them the preview knows the theme of the app and views such
as `ConstraintLayout` or `MaterialButton`. Press it again when you changed the dependencies.

Good to know:

- The first picture of a session takes 10 to 25 seconds, the next ones less than a second.
- Views written in your own app are gray boxes with their name.
- Jetpack Compose has no layout files, so there is no preview for it.
- *Load Libraries* fails with `Unsupported class file major version`: your Gradle does not know the Java that NetBeans runs with.
  Choose an older Java for Gradle in the properties of the project.

## Emulators and devices

*Android › Android Devices* lists the emulators and the connected devices. Start, cold boot, wipe or stop an emulator from its
context menu, or create one with *New Emulator...*.

Below a running device:

- **Storage**: pictures, downloads and the like
- **Files of Debuggable Apps**: databases and preferences of the apps that you build yourself
- **All Files**: what the device lets you see

Open a copy, download, upload, create folders or delete through the context menu.

## Requirements

- Apache NetBeans 17 or newer
- The Android SDK, for example from Android Studio. The plugin looks into `ANDROID_HOME` and the usual folders; another one:
  *Android › Android SDK...*
- For new emulators also the *Android SDK Command-line Tools* and a system image, both from the SDK Manager

## Development

```
gradlew :android-support:build    # unit tests and NBM
gradlew :android-support:run      # NetBeans with this plugin
```
