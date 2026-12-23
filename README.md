# Bento Hub 16

[Srpski](README.sr.md)

Bento Hub 16 turns an old Android tablet into an always-on wall or desk dashboard. It shows a large clock,
weather, your next event, today's note and tasks, unread mail and a focus timer, and it doubles as a radio,
alarm clock and remote control for music on your PC. A small Windows companion, **BentoBridge**, supplies
data from Obsidian, Gmail and Google Calendar and executes media commands over the local network. The app
runs on Android 4.1 (API 16) and newer, with no Google Play Services and a footprint of about 17 MB of RAM.

The app interface is available in English and Serbian (`bento-hub-16-en.apk` / `bento-hub-16-sr.apk`; the language can
also be switched in Settings).

## Features

- **Hub** – clock readable from across the room, date, weather with a 24-hour chart and advice, next event,
  today's daily note, tasks, unread mail and a one-tap focus session.
- **Tasks** – today's tasks and vault-wide deadlines; swipe to complete, with undo. Gmail unread list.
- **Notes** – today's Obsidian daily note (created from your template in one tap) and quick notes.
- **Audio** – PC remote (now playing, play/pause, seek, volume, YouTube search, PC music library) and
  tablet playback: 30+ Serbian radio stations with fallback URLs, local music, ambient sounds
  (rain, brown noise, wind) and a sleep timer.
- **Focus** – timer from 5 to 90 minutes linked to the current task, with a 7-day statistics chart.
- **Alarm clock** – 4 built-in tones, radio or rain, gradual fade-in, snooze, rescheduled after reboot.
- **Morning briefing**, **screensaver** with pixel shift, and an optional kiosk (home screen) mode.
- **Themes** – Bento Glass (light and dark, default), Liquid Glass, Mocha and Tokyo Night; three fonts
  (Inter, Manrope, JetBrains Mono).
- **Automatic night mode** – driven by the light sensor where available (including screen brightness),
  otherwise by local sunset.
- **Works offline** – every screen renders from cache; changes made on the tablet are queued and synced
  when the PC is back.
- **Low resource use** – about 17 MB RAM on the tablet, BentoBridge at or below 30 MB on the PC.

## Requirements

| Component | Requirement |
|---|---|
| Tablet | Android 4.1 (API 16) or newer, any screen size, landscape or portrait |
| PC (optional) | Windows 10 or 11, Python 3.12, on the same local network as the tablet |
| Installation | [Android platform tools](https://developer.android.com/tools/releases/platform-tools) (`adb`) or sideloading the APK |

Without BentoBridge the tablet still provides the clock, weather (fetched directly), radio, local music,
ambient sounds, focus timer and alarm.

## Quick start

### Tablet

1. Download `bento-hub-16-en.apk` from the [latest release](../../releases/latest).
2. Enable USB debugging on the tablet and connect it to the PC.
3. Install the app:
   ```
   adb install -r bento-hub-16-en.apk
   ```
   On Windows you can run `scripts\windows\install-app.bat` instead.

### Windows companion (BentoBridge)

1. Install [Python 3.12](https://www.python.org/downloads/windows/) and tick "Add python.exe to PATH".
2. Run `scripts\windows\install-bridge.bat`. It copies the bridge to `%LOCALAPPDATA%\BentoBridge`, creates a
   virtual environment, enables autostart and starts the bridge.
3. Set your location from a command prompt in `%LOCALAPPDATA%\BentoBridge`, then restart the bridge
   (`stop-bridge.bat`, then `autostart-on.bat`):
   ```
   python bento_config.py set-location "Belgrade"
   ```
4. Open the app on the tablet. It finds the bridge automatically within about 10 seconds.

See [docs/installation.md](docs/installation.md) for ADB over Wi-Fi, autostart and troubleshooting.

## Configuration

BentoBridge reads `config.json` next to `bento_bridge.py`. The file is created from `config.example.json`
on first start and is excluded from version control.

| Key | Purpose |
|---|---|
| `location` | `{ "name", "lat", "lon" }` used for weather and sunset |
| `vault_path` | Path to your Obsidian vault |
| `gmail` | `{ "user", "app_password" }` – a Gmail [app password](https://support.google.com/accounts/answer/185833), read-only access |
| `calendar_ics` | Private iCal (ICS) address of a Google Calendar |
| `music_dir` | Folder with music for the PC player and for streaming to the tablet |

All keys are optional. Full reference: [docs/configuration.md](docs/configuration.md).

## Build from source

The APK is built without Gradle on Linux:

```
sudo apt install aapt dalvik-exchange apksigner zipalign android-sdk-platform-23 openjdk-17-jdk-headless
scripts/build-apk.sh
```

The outputs are `build/bento-hub-16-en.apk` and `build/bento-hub-16-sr.apk`. Every build runs `scripts/tools/api16-audit.py`, which fails the build
on any call above API 16. You need your own signing keystore; the build never creates one. Details in
[docs/development.md](docs/development.md).

## Repository layout

```
bento-hub-16/
├── src/
│   ├── android/            Android app (Java 7, API 16, no Gradle)
│   │   ├── AndroidManifest.xml
│   │   ├── src/main/java/  io.github.bentohub.*
│   │   ├── res/
│   │   └── assets/         fonts, radio list, alarm tones
│   └── bridge/             BentoBridge, Windows companion (Python)
├── scripts/
│   ├── build-apk.sh        APK build
│   ├── tools/              api16-audit.py, gen-alarm-tones.py
│   └── windows/            install, autostart and ADB helpers (dev/ holds test scripts)
├── docs/                   architecture, installation, configuration, development, roadmap, specification
├── assets/                 repository media
├── CHANGELOG.md
├── LICENSE
└── README.md
```

## Documentation

- [Architecture](docs/architecture.md)
- [Installation](docs/installation.md)
- [Configuration](docs/configuration.md)
- [Development](docs/development.md)
- [Roadmap](docs/roadmap.md)
- [Technical specification](docs/specification.md) ([srpski](docs/specification.sr.md))
- [Changelog](CHANGELOG.md)

## License

[MIT](LICENSE). Bundled fonts are licensed under the SIL Open Font License 1.1; see `LICENSE` for
third-party notes.
