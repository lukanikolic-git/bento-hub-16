# Changelog

All notable changes to this project are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project adheres to
[Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

## [0.9.4] - 2026-12-23

### Added
- English and Serbian interface, switchable in Settings.
- Two builds of the same app: `bento-hub-16-en.apk` and `bento-hub-16-sr.apk`, which differ only in the default language.

### Changed
- Liquid Glass is now a true black dark theme and a neutral grey light theme, without blue tints.

### Added
- Bridge location setting: `location` (`name`, `lat`, `lon`) in `config.json` and the
  `bento_config.py set-location "<city>"` command.
- English documentation in `docs/` (architecture, installation, configuration, development, roadmap,
  specification) and a Serbian README and specification.

### Changed
- One universal APK, `bento-hub-16.apk`, for Android 4.1 and newer on any screen size. Bluetooth and the light
  sensor are optional and detected at runtime.
- Application id changed to `io.github.bentohub`. The new id installs as a separate app; uninstall older
  builds first.
- Vault setting renamed to `vault_path`; no city or personal path is hard-coded any more.
- Repository layout: `src/android`, `src/bridge`, `scripts/` (build, tools, Windows helpers), `docs/`, `assets/`.

### Removed
- Separate `nobt` and `bt` build variants.
- Internal progress reports from `docs/`.

## [0.9.2] - 2026-12-21

### Changed
- Standard repository structure with kebab-case names; changelog moved out of the README.
- Windows user scripts renamed in English (`install-app.bat`, `install-bridge.bat`, `connect-tablet-wifi.bat`,
  `stop-bridge.bat`, `autostart-on.bat`, `autostart-off.bat`, `run-bridge-console.bat`); test scripts moved to
  `scripts/windows/dev/`. No hard-coded addresses.
- `.gitattributes` enforces CRLF for `.bat` files.
- The build stops with an error instead of generating a signing key.

### Removed
- Bridge runtime state (`applied_ops.json`) from version control.
- Obsolete phase test scripts.

## [0.9.1] - 2026-12-21

### Added
- MIT license.
- Screen brightness follows the light sensor in four steps (below 5 lx 15 %, below 40 lx 35 %, below 250 lx
  60 %, otherwise system brightness).

### Changed
- Night mode is automatic by default: by light sensor where available, otherwise by sunset. Applied once to
  existing installations.
- The morning briefing closes itself after 60 seconds (never while the alarm is ringing).

## [0.9.0] - 2026-12-21

### Changed
- Settings scroll bar no longer covers values.
- Portrait Hub gives the forecast at least half of the height.
- Gmail row is hidden until mail is configured.
- Gesture hints and technical jargon removed from UI text.
- Calm top bar: Wi-Fi as an icon only; colour only when the PC is unreachable or the battery is at or below 15 %.
- Weather temperature at size 72 so that the clock stays dominant; selected focus duration in the full accent
  colour; player shows the station name instead of a hint.
- Portrait chart is shorter; dock title wraps to two lines without a source label.
- Screensaver can run around the clock; progress bar shown only while audio plays.

### Added
- Log entries for alarm Dismiss and Snooze taps.
- Roadmap to v1.0.

## [0.8.2] - 2026-12-21

### Changed
- One column grid (7/5; Tasks 50/50; Audio mirrored 5/7) and heading scale 28 / 20 / 15–16.
- Both Settings columns scroll, with a visible scroll bar and faded edge.
- Empty states for Tasks, Audio and Notes; "Today" card on the Hub; buttons at least 44 units.
- Icons and source labels use the theme colour; Tokyo Night focus border also on Tasks.
- Alarm screen is fully opaque, without top bar and dock.

### Fixed
- The previous UI tree is released after a theme change (focus and input method references, animators,
  background loop).
- Top and audio bars no longer recreate backgrounds or text every 2 seconds when nothing changed.
- Background view no longer creates shaders every minute; focus ring ticks computed in `onSizeChanged`.

### Removed
- All remaining code of the former wood theme.

## [0.8.1] - 2026-12-21

### Fixed
- Alarm and focus sounds play on `STREAM_MUSIC`; the alarm stream is nearly inaudible on some tablets.
  Volume rises from 25 % to 100 % over 90 seconds; test playback uses full app volume and warns when the
  media volume is 0.

### Added
- Full-screen alarm view with the time, a 96-unit Dismiss button and a separate "Snooze 9 min"; Dismiss shows
  the day overview.

### Changed
- Settings: scrolling left column, natural row heights, fixed header.
- Forecast advice on its own line; portrait Hub puts the clock above a full-width forecast.
- Smallest text 13; secondary text contrast at least 4.8:1 in every theme.
- Dock hidden on the Audio screen; Tokyo Night background animation at 8 fps.

## [0.8.0] - 2026-12-21

### Added
- **Tokyo Night** theme in a tiling-window style: sharp corners, 8-unit gaps, 2-unit focus border, workspace
  bar, workspace transition (220 ms) and an animated background (about 10 fps, paused in the background and
  in the screensaver).
- Alarm with four built-in, offline tones (Marimba, Digital beep, Classic bell, Sunrise), generated by
  `scripts/tools/gen-alarm-tones.py`. Radio and rain remain available; a failed radio stream falls back to a tone.
- Alarm settings: sound, station, days and a test button. Snooze 9 minutes and Dismiss while ringing.

## [0.7.1] - 2026-12-21

### Changed
- Smooth backgrounds: 32-bit textures without dithering and a softer orb falloff.
- One spacing scale on a 4-point grid (4 / 8 / 12 / 16 / 20 / 24 / 32): screen margin and card gutter 16,
  card padding 20.
- The wood theme is replaced by **Mocha** (dark coffee, cream text, copper accent).

## [0.7.0] - 2026-12-21

### Added
- **Bento Glass** theme, now the default: Alabaster (light) and Graphite (dark), switched automatically by
  day and night, with Night Amber at bedtime.
- Three surface tiers: glass for primary areas, flat surfaces for secondary content, hairlines for the rest.

### Changed
- Navigation uses text tabs with a 2-unit underline; status shown as plain text; slimmer bottom dock.
- Settings grouped into Appearance and display, Sound and alarm, and System; diagnostics as a spec sheet.

## [0.6.4] - 2026-12-21

### Changed
- Sliders at most 24 units thick; blue fill in the light appearance, white in the dark one.
- The fullscreen switch explains that hiding the system bar requires root.

## [0.6.3] - 2026-12-21

### Added
- Optional fullscreen mode on rooted devices (stops the system bar; Android 4.1 has no immersive mode).

### Changed
- Lower bridge internet usage: weather every 20 minutes without TLS, mail every 10 minutes, calendar every
  30 minutes with gzip and conditional requests. The log reports daily usage.

## [0.6.2] - 2026-12-21

### Added
- Tabs with icons, labels and individual colours; the active-tab indicator takes the tab colour.
- Screensaver row in Settings (at night, always, off) with a preview; "at night" follows sunset when there is
  no light sensor.

## [0.6.1] - 2026-12-21

### Added
- Fonts: Inter (default), Manrope and JetBrains Mono, subset to Latin with tabular digits (SIL OFL 1.1).
- Screensaver styled after the active theme.

### Changed
- System colour palette and clearer glass; thinner icons.

## [0.6.0] - 2026-12-21

### Added
- **Liquid Glass** theme with light and dark appearances and Night Amber: fluid backdrop, frosted glass through a
  small shader texture (no blur), floating bars, active-tab indicator, capsule sliders.
- Theme and appearance selection in Settings.
- `preview_mode` launch extra for screenshots without changing preferences.

## [0.5.4] - 2026-12-21

### Fixed
- Media player prepared on a dedicated thread so that a blocking vendor player never freezes the UI.
- Bottom bar icons and the Focus card in portrait.

## [0.5.3] - 2026-12-21

### Added
- Radio alarm with a 2-minute fade-in, rain as fallback, rescheduled after reboot.
- One-tap daily note from the vault template.
- Google Calendar (private ICS address) as a source for the next event.
- Deadlines collected from the whole vault on the Tasks screen.
- Weekly focus statistics.
- Bridge finds an Obsidian vault automatically when the configured path is missing and retries every minute.

### Fixed
- Button triangles and the settings icon in portrait.

### Changed
- Bridge memory target lowered to 30 MB.

## [0.5.2] - 2026-12-21

### Changed
- Top bar shows the battery level with a charging indicator; battery temperature appears only as a warning
  at 40 °C or more.

## [0.5.1] - 2026-12-21

### Fixed
- Portrait layout measures the real available space.
- Glass made darker for readability.

### Changed
- Non-working stations removed (32 stations).
- Bridge fetches weather over plain HTTP without loading `ssl` (about 5 MB less memory).

## [0.5.0] - 2026-12-21

### Added
- Rotation: landscape and portrait without restarting the activity.
- Radio stations with fallback URLs, a 15-second prepare timeout and automatic skipping of dead stations.
- Glass card style over a generated background.

## [0.4.0] - 2026-12-21

### Added
- Direct weather fetch when the PC is unavailable for more than 30 minutes; 24-hour weather chart with advice.
- Automatic night mode and warm night clock.
- Tablet audio: local music, HTTP radio, ambient sounds (rain, brown noise, wind) and a sleep timer.
- PC deck: lock, screen off, sleep, mute, CPU and RAM.
- Tasks with swipe to complete and Gmail with undo.
- Focus log written to Obsidian; morning briefing.
- Outbox with UUIDs for all changes made on the tablet.

## [0.3.0] - 2026-12-20

### Added
- Live weather through the bridge.
- Obsidian daily note, quick notes to `inbox/`, tasks and next event from the vault.
- Gmail unread count and subject (IMAP, read-only).
- Notes tab and new weather icons.
- Bridge autostart, memory measurement and single-instance guard.

## [0.2.1] - 2026-12-20

### Changed
- Song title on two lines; faster reconnect (5 seconds).

## [0.2.0] - 2026-12-20

### Added
- BentoBridge (Python) and PC media remote: the Audio tab and bottom bar control music on the PC.

## [0.1.2] - 2026-12-20

### Fixed
- Focus ring centred; missing temperature shows a dash.

## [0.1.1] - 2026-12-20

### Added
- Display over the lock screen.

## [0.1.0] - 2026-12-20

### Added
- Bento dashboard UI, focus timer, settings and system functions: keep screen on, pixel shift, battery
  monitoring, return to Hub after inactivity, night mode and kiosk mode.
