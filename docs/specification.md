# Bento Hub 16: Technical Specification

| Field | Value |
|---|---|
| Document ID | BH16-TS-001 |
| Document version | 2.0 |
| Software version | 0.9.x |
| Date | 22 December 2026 |
| Template | arc42, aligned with ISO/IEC/IEEE 42010 |
| Serbian version | [specification.sr.md](specification.sr.md) |

---

## 1. Introduction and goals

### 1.1 Purpose
Bento Hub 16 turns an old Android tablet into an always-on wall or desk dashboard. It shows a clock, weather,
tasks and notes from Obsidian, unread Gmail and a focus timer, plays radio and local audio, works as an alarm
clock and acts as a remote control for media on a PC. The optional companion, BentoBridge, runs on Windows,
provides the data and executes commands.

### 1.2 Functional requirements

| ID | Requirement |
|---|---|
| FR-01 | Hub screen: clock, date, next event, weather with 24-hour chart and advice, note, mail, tasks, focus |
| FR-02 | PC media control: now playing, play/pause/next/previous, seek, volume, YouTube search, PC music library |
| FR-03 | Tablet audio: local music, HTTP radio (30+ stations with fallback URLs), ambient sounds, sleep timer |
| FR-04 | Obsidian: daily note, quick notes, tasks (swipe to complete), focus log, next event |
| FR-05 | Gmail: recent unread messages; hiding a message does not mark it as read by default |
| FR-06 | Focus timer, 5–90 minutes, bound to the current task, with 7-day statistics |
| FR-07 | Automatic night mode by light sensor (with screen brightness) or by sunset; warm night clock |
| FR-08 | Landscape and portrait without restarting the activity |
| FR-09 | Offline operation: caches, direct weather after 30 minutes, outbox for changes |
| FR-10 | Morning briefing between 06:00 and 11:00, closes itself after 60 seconds |
| FR-11 | Alarm with built-in tones, radio or rain; fade-in; snooze; survives reboot |
| FR-12 | One-tap daily note from the vault template |
| FR-13 | Google Calendar (private ICS) as a source for the next event |
| FR-14 | Deadlines from the whole vault |
| FR-15 | Weather location set in the bridge configuration |

### 1.3 Quality goals

| # | Goal | Measure |
|---|---|---|
| Q1 | Low resource use | Tablet PSS below 30 MB (measured about 17 MB), Java heap at or below 25 MB; bridge at or below 30 MB (hard limit 50 MB) |
| Q2 | Smooth on weak hardware | No allocations in `onDraw`; no blur or `clipPath`; shallow view tree |
| Q3 | Reliable without the PC | Every screen works from cache; no change is lost |
| Q4 | API 16 compatibility | Zero calls above API 16, checked automatically on every build |
| Q5 | Simple operation | One-click install and test scripts on Windows; documentation kept in step with the code |

---

## 2. Constraints

### 2.1 Technical constraints

| ID | Constraint | Consequence |
|---|---|---|
| C-01 | Android 4.1 (API 16) as the minimum | No AndroidX, Jetpack, Material, ConstraintLayout, RecyclerView, Play Services, OkHttp, VectorDrawable, RippleDrawable, `setElevation`, `java.time`, lambdas or streams |
| C-02 | Devices with 512 MB RAM and a 48 MB heap limit | No libraries, no large images, `largeHeap=false` |
| C-03 | Dual-core Cortex-A9 and Mali-400 class GPU | No blur, `clipPath` or `BlurMaskFilter`; avoid `canvas.scale` for paths |
| C-04 | Bluetooth may be missing | Audio can be routed through the PC; Bluetooth is optional |
| C-05 | Old TLS stack on Android 4.1 | Plain HTTP where possible; TLS 1.2 socket factory as a fallback for weather |
| C-06 | No immersive mode before Android 4.4 | Fullscreen theme and low-profile system UI; the navigation bar stays visible without root |
| C-07 | Light sensor may be missing | Night mode falls back to sunset |
| C-08 | PC internet traffic must stay low | Long intervals, gzip, conditional GET, byte counter |

### 2.2 Conventions
- Windows scripts are run by double-click: CRLF line endings, no pipes, window stays open on errors.
- The signing key and `config.json` never enter version control.

---

## 3. Context and scope

### 3.1 Business context

```
                 ┌──────────────┐
     User ──────▶│  Bento Hub   │  (tablet: touch, viewed from a distance)
                 │  (tablet)    │
                 └──────┬───────┘
                        │ LAN (Wi-Fi)
                 ┌──────▼───────┐        ┌───────────────────┐
                 │  BentoBridge │───────▶│ Open-Meteo        │ weather
                 │  (Windows PC)│───────▶│ Gmail IMAP        │ mail
                 └──────┬───────┘───────▶│ Google Calendar   │ ICS
                        │                └───────────────────┘
          ┌─────────────┼────────────────┐
   Obsidian vault   Media sessions    PC music
   (Markdown)       (SMTC, Core Audio) (MCI)

Tablet directly: Open-Meteo (fallback), HTTP radio stations.
```

### 3.2 Technical context

| Interface | Protocol | Port | Direction |
|---|---|---|---|
| PC discovery | UDP broadcast | 47016 | Tablet → LAN, bridge replies |
| Bridge API | HTTP/1.0 + JSON | 47017 | Tablet → bridge |
| Weather | HTTP (HTTPS fallback) | 80 / 443 | Bridge → Open-Meteo; tablet directly after 30 min |
| Mail | IMAPS | 993 | Bridge → Gmail |
| Calendar | HTTPS (ICS) | 443 | Bridge → Google Calendar |
| Radio | HTTP (Icecast / Shoutcast) | various | Tablet → stations |
| Manual bridge address | Android broadcast `SET_BRIDGE` | – | ADB → tablet |
| Install and test | ADB (USB or TCP) | 5555 | PC → tablet |

---

## 4. Solution strategy

| Decision | Approach | Goal |
|---|---|---|
| Platform | Plain Android SDK, Java 7 syntax, no libraries | Q1, Q4 |
| UI | Built in code; design-unit scaling; custom Canvas views | Q1, Q2 |
| Look | Glass from gradients and a tiny frost texture, no blur | Q1, Q2 |
| Responsibilities | PC handles media sessions, vault, mail and calendar; the tablet is a thin client | Q1, Q3 |
| Resilience | Caches everywhere; UUID outbox; direct weather fallback | Q3 |
| Build | Script-based toolchain without Gradle, plus a `javap` audit | Q4 |
| Operation | Install, autostart and test scripts for Windows | Q5 |

---

## 5. Building block view

### 5.1 Level 1: system

| Block | Technology | Size |
|---|---|---|
| Tablet app (`io.github.bentohub`) | Java 7 syntax, Android SDK, API 16 | about 48 files, 9,500 lines; APK about 1 MB with fonts and tones |
| BentoBridge | Python 3.12 in a virtual environment | 8 modules, about 1,800 lines |
| Scripts | Windows Batch + ADB + curl; Bash + Python for the build | install, autostart, ADB over Wi-Fi, device tests, build, audit |

### 5.2 Level 2: tablet app

| Package | Contents | Responsibility |
|---|---|---|
| `ui` | MainActivity, HubScreen, TasksScreen, NotesScreen, AudioScreen, FocusScreen, SettingsScreen, TopBar, AudioBar, NightClockView, BriefingView, Ui, Palette, TimeFmt, GlassBackdrop | Single activity with six screens, bars, themes, scaling |
| `views` | BackgroundView, IconView, WeatherChartView, RingView, FocusWeekView, SwipeRow, LevelBar, ToggleView, TightText, LiquidGlassDrawable | Custom Canvas drawing |
| `weather` | WeatherStore, Forecast, WeatherAdvice, WeatherInfo | Forecast, cache, advice, direct fetch |
| `audio` | Tablet player, ambient synthesizer, alarm tones, audio device hooks | Radio with URL fallback, local files, synthesis |
| `sync` | PcBridge, BridgeConfigReceiver | Discovery, HTTP client, outbox, caches |
| `sys` | NightController, PixelShifter, IdleWatcher, BatteryMonitor, ConnectivityMonitor, SystemBar, AlarmClock, AlarmReceiver | Sensors, system events, alarm |
| `data` | Prefs, FocusTimer, DailyNote | Settings and state |

### 5.3 Level 2: BentoBridge

| Module | Responsibility |
|---|---|
| `bento_bridge.py` | HTTP server and router, UDP reply, LAN filter, single instance, memory logging |
| `media_pc.py` | SMTC, Core Audio (comtypes + pycaw interfaces), MCI player, PC actions, CPU and RAM via ctypes |
| `bento_weather.py` | Open-Meteo over a raw HTTP socket, HTTPS as fallback |
| `bento_vault.py` | Obsidian reads, atomic writes, idempotent operations (`applied_ops.json`), deadlines with an mtime cache, focus week, daily note from template |
| `bento_mail.py` | Gmail IMAP (UID, `BODY.PEEK`) |
| `bento_calendar.py` | Line-based ICS parser, recurrences (RRULE, EXDATE), next event, no tzdata dependency |
| `bento_config.py` | Defaults, merging missing keys into `config.json`, location lookup |
| `bento_mem.py` | `GetProcessMemoryInfo` and network byte counter |

The HTTP API is listed in [architecture.md](architecture.md#http-api-overview).

---

## 6. Runtime view

### 6.1 PC discovery and status
1. The tablet sends a UDP broadcast to port 47016; the bridge replies with its name and HTTP port.
2. Every 2 seconds `PcBridge` calls `GET /api/status` on a `HandlerThread` and builds an immutable `Status`.
3. The UI thread receives it through a `Handler` and refreshes only the views that changed.
4. After three failures the PC is shown as offline and discovery is retried every 5 seconds.

### 6.2 Completing a task (outbox)
1. The user swipes a task; an animation and a 5-second undo appear.
2. After 5 seconds the operation `{uuid, op: toggle, ...}` is stored in the outbox (`SharedPreferences`).
3. When the PC is reachable the outbox is flushed in order; the bridge checks `applied_ops.json` and applies
   only new operations.
4. The vault write is atomic (temporary file and `os.replace`).

### 6.3 Weather without the PC
1. The tablet always shows the cached forecast with its age.
2. If the bridge has been unreachable for more than 30 minutes, `WeatherStore` fetches Open-Meteo over HTTP,
   then over HTTPS with a TLS 1.2 socket factory.
3. The result is normalised to the same shape as the bridge response.

### 6.4 Rotation
1. The activity is not restarted (`configChanges`).
2. `onConfigurationChanged` → `Ui.init` → `buildUi()`; the root view measures the real space and rebuilds if
   needed.
3. `Ui.flip` turns two-column rows into columns; data is re-applied from the caches.
4. Before rebuilding, `releaseUi()` stops animators and releases focus so the old view tree is collected.

### 6.5 Radio with fallback URLs
1. `playRadio(i)` → `MediaPlayer.prepareAsync` with a 15-second timeout, on a dedicated thread because some
   vendor players block for a long time.
2. On error or timeout the next URL is tried; when none is left the station is marked as unavailable, dimmed
   and skipped.
3. Wi-Fi and partial wake locks are held only while audio is playing.

### 6.6 Alarm
1. `AlarmClock` schedules the next occurrence with `AlarmManager`; `AlarmReceiver` reschedules after boot.
2. When the alarm fires, the screen turns on and a full-screen, opaque alarm view appears.
3. The source plays on `STREAM_MUSIC`, rising from 25 % to 100 % over 90 seconds. A radio failure falls back to
   a built-in tone.
4. Snooze (9 minutes) uses its own pending intent; Dismiss stops every source and shows the day overview.

### 6.7 Night mode
1. With a light sensor: the theme switches by ambient light and screen brightness follows four steps
   (below 5 lx 15 %, below 40 lx 35 %, below 250 lx 60 %, otherwise system brightness).
2. Without a light sensor: the theme switches at local sunset and sunrise from the forecast (21:00–07:00 when no
   forecast is available).
3. During bedtime hours the screensaver shows a dim amber clock on black.

---

## 7. Deployment view

| Node | Installed | How |
|---|---|---|
| Android tablet | `bento-hub-16-en.apk` / `-sr.apk` | `adb install -r` or `install-app.bat` |
| Windows PC | BentoBridge in `%LOCALAPPDATA%\BentoBridge` with a Python virtual environment and a hidden autostart entry | `install-bridge.bat` |
| Build machine (Linux) | aapt, javac, dalvik-exchange, zipalign, apksigner, `android.jar` (API 23 as boot class path) | `scripts/build-apk.sh` |
| GitHub | Source, documentation, releases | Releases carry the APK and checksums |

---

## 8. Cross-cutting concepts

### 8.1 UI in code and scaling
There are no XML layouts. `Ui.s(v)` converts design units (1024×720 landscape, 720×1024 portrait) to pixels,
using the real size of the root view, so any resolution and density is supported.

### 8.2 Visual language

**Themes**

| Theme | Character |
|---|---|
| Bento Glass (default) | Light "Alabaster" (warm stone, ink text, sage accent `#2D6A4F`) and dark "Graphite" (smoked graphite, brass accent `#D4A359`); glass only for primary areas |
| Liquid Glass | True black dark appearance and neutral grey light appearance with layered glass surfaces |
| Mocha | Dark coffee and cocoa, cream text, copper accent `#D08A5C` |
| Tokyo Night | Tiling-window style: sharp corners, 8-unit gaps, 2-unit focus border in `#7AA2F7`, workspace bar, animated backdrop at about 10 fps |
| Night Amber | Bedroom mode: dim amber on black, used automatically at night |

**Surface tiers:** 1 = glass (`Ui.hero`: weather, player, settings group); 2 = flat surface (`Ui.flat`);
3 = containerless (text and a 1-unit `Ui.hairline`). Pills only for real switches and selectors.

**Glass rendering:** a 256×192 fluid backdrop and a 64×64 frost texture (ARGB_8888, no dithering, window
RGBA_8888) are generated once and reused. `LiquidGlassDrawable` draws a soft shadow (primary surfaces only),
the frost through a `BitmapShader` mapped to the card position with a 1.08× lens, the body and meniscus in one
gradient and a 1-pixel rim on pixel centres. `GlassBackdrop.USE_SHADER_FROST` falls back to gradients only if a
GPU shows artefacts.

**Spacing:** 4-point scale (4 · 8 · 12 · 16 · 20 · 24 · 32). Screen margin = card gutter = 16; card padding 20;
title to content 12. Grid 7/5; headings 28 / 20 / 15–16; smallest text 13; touch targets at least 44.

**Fonts:** Inter (default, Inter Display for large numerals), Manrope and JetBrains Mono Nerd Font Mono; all
subset to Latin and Latin Extended-A with tabular digits; SIL OFL 1.1.

### 8.3 Drawing performance
No allocations in `onDraw`; icon paths are built in `onSizeChanged` in pixel space; no `canvas.scale` for paths;
a new `Path` object is created whenever geometry changes. Bars redraw only when their content changes.

### 8.4 Resilience and caching
Caches (`hub_cache`, `tasks_cache`, `mail_cache`, `weather_json`) live in `SharedPreferences`. Every change goes
through the UUID outbox and the bridge applies operations idempotently.

### 8.5 Security
- The bridge accepts only private, loopback and link-local addresses and allow-listed commands.
- `/api/admin/quit` is accepted only from the local machine.
- Music is served only from `music_dir`, with a path traversal check.
- Mail uses an app password stored only in `config.json`, which is not in git; the password is never logged.
- Mail is read with `BODY.PEEK`; marking as read requires `gmail_allow_mark_read`.

### 8.6 Build chain
`aapt` → `javac` (Java 7 syntax) → `api16-audit.py` (`javap -c -p` with a deny-list; any hit fails the build) →
`dalvik-exchange` → `zipalign` → `apksigner` (v1 + v2). `BuildConfig` is generated by the build script.

### 8.7 Testing
`test-tablet.bat` installs the APK over ADB, captures every screen in every theme in both orientations, opens the
alarm screen and collects `meminfo`, `gfxinfo` and `top`. `test-radio-alarm.bat` checks radio streams from the PC,
plays stations on the tablet and inspects logcat. Both restore the rotation setting and do not write app
preferences (`preview_mode`, `preview_font`).

---

## 9. Architecture decisions

| ID | Decision | Rationale | Consequence |
|---|---|---|---|
| ADR-01 | No Gradle; script-based build chain | Small project; Gradle and current plugins no longer target API 16 comfortably | Fast builds; API audit via `javap` instead of lint |
| ADR-02 | UI in code, no XML layouts | Faster start-up, fewer objects, simple rotation | More Java code; factories in `Ui` |
| ADR-03 | PC as the media and data hub | Credentials stay on the PC; tablets may lack Bluetooth and modern TLS | Tablet is a remote control plus its own audio |
| ADR-04 | Bridge in Python | Access to Windows APIs, fast development | Memory kept low by lazy imports |
| ADR-05 | Glass without blur | Weak GPUs and 512 MB RAM | Glass from gradients and a small texture |
| ADR-06 | UUID outbox | Changes must be neither lost nor duplicated | The bridge keeps `applied_ops.json` |
| ADR-07 | Weather on the bridge over plain HTTP | `ssl` adds about 5 MB of RAM | HTTPS only as a fallback |
| ADR-08 | Rotation by rebuilding the UI and `Ui.flip` | No activity restart, no duplicate layouts | One code path for both orientations |
| ADR-09 | Radio with multiple URLs and auto-skip | Stations change addresses; HLS is unreliable on 4.1 | HTTP MP3/AAC only; failed stations dimmed |
| ADR-10 | Frost texture through `BitmapShader` | Real blur is unaffordable; a 64×64 texture is tiny and GPU filtering is free | Glass look in at most four passes; fallback switch |
| ADR-11 | All audio on `STREAM_MUSIC` | `STREAM_ALARM` is nearly inaudible on some tablets | Alarm volume follows media volume |
| ADR-12 | One universal APK | Simpler releases; optional hardware detected at runtime | Bluetooth and light sensor declared as not required |
| ADR-13 | Location in bridge configuration | No hard-coded city; works anywhere | `set-location` command geocodes a place name |

---

## 10. Quality scenarios and measurements

Reference device: Android 4.1.1, dual-core Cortex-A9, Mali-400, 1024×768, 512 MB RAM, no Bluetooth, no light sensor.

| Scenario | Expected | Measured |
|---|---|---|
| All screens, radio and ambient | PSS below 30 MB | about 17 MB PSS, heap about 8.5 MB |
| Start-up | below 3 s | about 1.2 s |
| PC discovery | below 30 s | about 10 s |
| Offline | All screens from cache | Confirmed |
| CPU, radio playing | below 25 % | about 10 % |
| CPU, idle | – | 1–3 % (Tokyo Night animated backdrop about 8 %) |
| Bridge memory | at or below 30 MB | about 19 MB at start, 23–24 MB in use |
| API 16 compatibility | zero forbidden calls | about 520 references, zero forbidden |
| Alarm tone audibility | heard every time | 15 of 15 test runs |

---

## 11. Risks and technical debt

| Risk | Impact | Mitigation |
|---|---|---|
| Radio stations change URLs | Station stops working | Fallback URLs, auto-skip, checked by the radio test |
| HTTPS on Android 4.1 | Some sources unreachable | Plain HTTP where possible; TLS 1.2 factory for weather |
| Obsidian vault not found | Empty tasks and notes | Automatic search and retry; reason written to the log |
| Loss of the signing key | Updates require uninstalling | Key kept outside the repository with a backup |
| Bridge memory above 30 MB | Budget exceeded | Lazy imports, HTTP without `ssl`; measured in every test |
| `BitmapShader` artefacts on some GPUs | Dirty glass | `USE_SHADER_FROST = false` |
| Path cache of the Android 4.1 renderer | Stale icon after a size change | New `Path` on every change, never in `onDraw` |

---

## 12. Glossary

| Term | Meaning |
|---|---|
| API 16 | Android 4.1 (Jelly Bean) |
| BentoBridge | Companion Python program on the PC |
| Outbox | Queue of tablet changes waiting for the PC; each has a UUID |
| SMTC | Windows System Media Transport Controls |
| MCI | Windows Media Control Interface (file playback) |
| PSS | Proportional Set Size, Android process memory measure |
| Design unit | Length unit scaled to the screen (`Ui.s`) |
| ADR | Architecture Decision Record |

---

## Appendix: document history

| Version | Date | Change |
|---|---|---|
| 1.0 | 2026-12-21 | First arc42 version |
| 1.1–1.9 | 2026-12-21 | Updates for releases 0.5.3 to 0.9.0 |
| 2.0 | 2026-12-22 | Cleaned for public release: universal APK, new application id, configurable location, current themes |

The release history is in [CHANGELOG.md](../CHANGELOG.md).
