# AE Flash Launcher

**AE Flash Launcher** is an Android WebView launcher for classic Artix Entertainment Flash games, powered by [Ruffle](https://ruffle.rs/).

It provides a simple full-screen game selector and loads each supported game from its official online source.

> This is an unofficial fan-made project. It is not affiliated with, endorsed by, or maintained by Artix Entertainment.

https://github.com/All4ndenys/AE-Flash-Launcher/releases

## Credits

Made by **Etaiver**.

Special thanks to:

- The [Ruffle](https://ruffle.rs/) project for Flash emulation.
- Artix Entertainment for the original games.

## Supported Games

- **DragonFable**
- **AQWorlds**
- **AdventureQuest**
- **MechQuest**

## Features

- Clean Android launcher for multiple AE Flash games.
- Full-screen Ruffle player inside Android WebView.
- Game selection menu.
- Per-game configuration panel.
- Renderer switching for compatibility testing.
- Cache clearing option.
- DragonFable loader detection from the official page.
- AdventureQuest SWF/base detection from the official page.
- AQWorlds local socket proxy support for server connections.

## How It Works

The app uses Android WebView to host local HTML pages stored in `app/src/main/assets/www`.

Each page loads Ruffle from the bundled assets and then starts the selected game using official online SWF URLs or official page detection logic.

The currently supported game entry points are:

| Game | Source |
| --- | --- |
| DragonFable | `https://play.dragonfable.com/game/web.asp` |
| AQWorlds | `https://game.aq.com/game/` |
| AdventureQuest | `https://aq.battleon.com/game/web?launchtype=medium` |
| MechQuest | `https://play.mechquest.com/game/web.asp` |

## Requirements

- Android Studio
- Android SDK
- JDK 17
- Android 8.0 Oreo or newer

The project currently uses:

- `minSdk 26`
- `targetSdk 35`
- `compileSdk 35`

## Build Instructions

Open the project folder in Android Studio:

```text
/AE Flash Launcher
```

Then use:

```text
Build > Make Project
```

To generate a debug APK:

```text
Build > Build Bundle(s) / APK(s) > Build APK(s)
```

The debug APK will be generated at:

```text
app/build/outputs/apk/debug/app-debug.apk
```

## Installing on a Device

You can install directly from Android Studio using the **Run** button, or install the generated APK manually on an Android device.

For manual installation, the device must allow installation from unknown sources.

## Project Structure

```text
app/
  src/main/
    java/com/noisdois/dragonfable/
      MainActivity.java
    assets/
      ruffle/
      www/
        index.html
        dragonfable.html
        aqw.html
        adventurequest.html
        mechquest.html
    res/
      drawable/
      mipmap-*/
```

## Notes

- The games are not bundled inside the APK.
- The app depends on the official online game files being available.
- Compatibility may change as Ruffle evolves.
- Some Flash features may not work perfectly on Android WebView.
- AQWorlds requires extra socket handling, implemented locally in `MainActivity.java`.

## Legal

All game names, artwork, SWF files, and related assets belong to their respective owners.

This project is intended as a fan-made launcher/emulation wrapper for personal and educational use.

