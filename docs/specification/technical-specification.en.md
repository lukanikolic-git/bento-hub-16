# Bento Hub 16: Technical Specification and Architecture Description

| Field | Value |
|---|---|
| Document ID | BH16-TS-001-EN |
| Document version | 1.9 |
| Software version | 0.9.2 (versionCode 25) |
| Date | 21 December 2026 |
| Status | Current; v0.5.1 awaiting on-device confirmation |
| Author | developer (developer): all code, build, tests and documentation |
| Template | arc42 (software architecture description), aligned with ISO/IEC/IEEE 42010 |
| Repository | `github.com/lukanikolic-git/bento-hub-16` |
| Serbian version | `specification/tehnicka-specifikacija.sr.md` |

---

## 1. Introduction and Goals

### 1.1 Purpose
Bento Hub 16 turns an old Android tablet (CMX Aquila, Android 4.1.1) into a wall or desk dashboard.
It shows a clock, weather for Beograd, tasks and notes from Obsidian, Gmail and a FOCUS timer, and it acts as a
remote control for music on the PC. A companion program, BentoBridge, runs on the Windows PC. It provides
the data and executes the commands.

### 1.2 Functional requirements (summary)

| ID | Requirement |
|---|---|
| FR-01 | HUB screen: clock, date, "Next:", weather with 24 h chart and advice, note, mail/tasks, FOCUS |
| FR-02 | PC audio control: now playing (SMTC), play/pause/next, seek, volume, YouTube search, PC music |
| FR-03 | Tablet audio: local music, HTTP radio (32 stations, Serbian first), ambient (rain, brown noise, wind), sleep timer |
| FR-04 | Obsidian: daily note, quick notes, tasks (swipe to check), focus log, "Next:" |
| FR-05 | Gmail: last 10–15 unread, swipe to hide (not marked as read by default) |
| FR-06 | FOCUS timer set by dragging a ring (5–90 min), bound to the "NOW" task |
| FR-07 | Automatic night mode (light sensor or sunset) and warm night clock |
| FR-08 | Rotation: landscape and portrait, without restarting the app |
| FR-09 | Offline operation: cache, direct weather after 30 min, Outbox for changes |
| FR-10 | Morning briefing 06:00–11:00 |
| FR-11 | Radio alarm with gradual fade-in and fallback (rain) |
| FR-12 | One-tap daily note from the vault template |
| FR-13 | Google Calendar (private ICS) in "Next:" |
| FR-14 | Deadlines from the whole vault and 7-day FOCUS statistics |

### 1.3 Quality goals (by priority)

| # | Goal | Measure |
|---|---|---|
| Q1 | **Low resource usage** | Tablet ≤ 25 MB Java heap (measured ~7 MB, ~11.4 MB PSS); bridge ≤ 30 MB (max 50) |
| Q2 | **Smoothness on weak hardware** | Zero allocations in `onDraw`; no blur or `clipPath`; shallow view hierarchy |
| Q3 | **Reliability without the PC** | All screens work from cache; no change is lost (Outbox) |
| Q4 | **API 16 compatibility** | 0 calls above API 16 (automatic audit on every build) |
| Q5 | **Maintainable without a programmer** | One-click install and test; documentation updated on every push |

### 1.4 Stakeholders

| Role | Who | Expectations |
|---|---|---|
| Development | developer (developer) | Code, build, tests, documentation, push |
| Future maintainer | developer in a new session | Rules in `developer.md`, this document, README |

---

## 2. Constraints

### 2.1 Technical constraints

| ID | Constraint | Consequence |
|---|---|---|
| C-01 | Android 4.1.1 (API 16) | No AndroidX, Jetpack, Material, ConstraintLayout, RecyclerView, ViewPager2, Play Services, OkHttp/Retrofit, VectorDrawable, RippleDrawable, `setElevation`, `java.time`, lambdas or streams |
| C-02 | 428 MB RAM, 48 MB heap limit | No libraries and no large images; `largeHeap=false` |
| C-03 | 2× Cortex-A9, Mali-400 | No blur, `clipPath` or `BlurMaskFilter`; HWUI 4.1 has `canvas.scale` bugs |
| C-04 | No Bluetooth | Audio goes through the PC; BT support only in the separate `bt` flavor |
| C-05 | Old TLS on 4.1 | Plain HTTP where possible; TLS 1.2 fallback only for weather |
| C-06 | No `SYSTEM_UI_FLAG_IMMERSIVE` | `Theme.NoTitleBar.Fullscreen` + `FLAG_FULLSCREEN` + `SYSTEM_UI_FLAG_LOW_PROFILE`; the tablet bar can only be hidden with root (`SystemBar`) |
| C-07 | No light sensor | Night mode "Auto: sunset" or manual; screensaver by sunset |
| C-08 | PC internet traffic must stay low | Sparse intervals, gzip, conditional GET, byte counter |

### 2.2 Organisational constraints
- Every phase requires explicit approval ("DA").
- After every task: commit, push and an up-to-date README.
- `.bat` files: CRLF, no `|` pipes, the window stays open.
- The signing key (`*.jks`) and `config.json` (Gmail password) never go into git.

---

## 3. Context and Scope

### 3.1 Business context

```
                 ┌──────────────┐
     korisnik ──────▶│  Bento Hub   │  (tablet: touch, viewed from a distance)
                 │  (tablet)    │
                 └──────┬───────┘
                        │ LAN (Wi-Fi)
                 ┌──────▼───────┐        ┌───────────────┐
                 │  BentoBridge │───────▶│ Open-Meteo    │ (weather)
                 │  (Windows PC)│───────▶│ Gmail IMAP    │ (mail)
                 └──────┬───────┘        └───────────────┘
                        │ local files / Windows APIs
          ┌─────────────┼───────────────┐
   Obsidian vault   Spotify/YouTube   PC music
   (Markdown)       (SMTC, Core Audio) (MCI)

Tablet directly: Open-Meteo (fallback), HTTP radio stations.
```

### 3.2 Technical context (interfaces)

| Interface | Protocol | Port | Direction |
|---|---|---|---|
| PC discovery | UDP broadcast | 47016 | Tablet → LAN → bridge replies |
| Bridge API | HTTP/1.1 + JSON | 47017 | Tablet → bridge |
| Weather | HTTP (HTTPS fallback) | 80/443 | Bridge → Open-Meteo; tablet directly after 30 min |
| Gmail | IMAPS | 993 | Bridge → Gmail |
| Calendar | HTTPS (ICS) | 443 | Bridge → Google Calendar |
| Radio | HTTP (Icecast/Shoutcast) | various | Tablet → stations |
| Configuration | Android broadcast `SET_BRIDGE` | — | ADB → tablet |
| Test/install | ADB (USB or TCP 5555) | 5555 | PC → tablet |

---

## 4. Solution Strategy

| Decision | Approach | Quality goal |
|---|---|---|
| Platform | Plain Android SDK, Java 7, no libraries | Q1, Q4 |
| UI | Built in code; design-unit scaling; custom Canvas views | Q1, Q2 |
| Look | "Rustic Glass": procedurally generated wood (once) + gradient glass, no blur | Q1, Q2 |
| Responsibilities | The PC does the heavy work (SMTC, Obsidian, Gmail); the tablet is a thin client | Q1, Q3 |
| Resilience | Everything cached; UUID Outbox; direct weather fallback | Q3 |
| Build | Hand-made toolchain without Gradle + `javap` audit | Q4 |
| Maintenance | One-click test scripts; `developer.md` rules for the developer | Q5 |

---

## 5. Building Block View

### 5.1 Level 1: system

| Block | Technology | Size |
|---|---|---|
| Tablet app (`io.github.bentohub`) | Java 7, Android SDK API 16 | 43 files, ~7,300 lines; APK ~234 KB |
| BentoBridge | Python 3.12 (venv) | 7 modules, ~1,300 lines |
| Test and install tools | Windows Batch + ADB + curl | 11 scripts, ~1,000 lines |
| Build | Bash + Python (`api16_audit.py`) | ~110 lines |

### 5.2 Level 2: tablet app

| Package | Contents | Responsibility |
|---|---|---|
| `ui` | MainActivity, HubScreen, TasksScreen, NotesScreen, AudioScreen, FocusScreen, SettingsScreen, TopBar, AudioBar, NightClockView, BriefingView, Ui, Palette, TimeFmt | Single activity with 6 screens, bars, palette, scaling |
| `views` | BackgroundView, IconView (33 icons), WeatherChartView, RingView, SwipeRow, LevelBar, ToggleView, TightText | Custom Canvas drawing |
| `weather` | WeatherStore, Forecast, WeatherAdvice, WeatherInfo | Forecast, cache, Serbian advice, direct fetch |
| `audio` | TabAudio, AmbientSynth, AudioController, AudioDeviceHook | Player, radio with URL fallback, synthesizer |
| `sync` | PcBridge, BridgeConfigReceiver | Discovery, HTTP client, Outbox, caches |
| `sys` | NightController, PixelShifter, IdleWatcher, BatteryMonitor, ConnectivityMonitor, AlarmClock, AlarmReceiver | Sensors, system events, alarm |
| `data` | Prefs, FocusTimer, DailyNote | Settings and state |
| `android/src/nobt/java` / `android/src/bt/java` | AudioDeviceHooks | No BT (no-op) / classic A2DP |

### 5.3 Level 2: BentoBridge

| Module | Responsibility |
|---|---|
| `bento_bridge.py` | HTTP server and router, UDP reply, security filter, single instance, RAM logging |
| `media_pc.py` | SMTC (pywinrt), Core Audio (comtypes + pycaw interfaces), MCI player, PC Deck, CPU/RAM (ctypes) |
| `bento_weather.py` | Open-Meteo over a raw HTTP socket, HTTPS as fallback |
| `bento_vault.py` | Obsidian: reads, atomic writes, idempotent operations (`applied_ops.json`); `Plan`: deadlines (mtime cache), FOCUS week, daily note from template |
| `bento_mail.py` | Gmail IMAP (UID, `BODY.PEEK`) |
| `bento_calendar.py` | Line-by-line ICS, recurrences (RRULE/EXDATE), next event, no tzdata |
| `bento_config.py` | Defaults, fills in missing keys in `config.json` |
| `bento_mem.py` | `GetProcessMemoryInfo` for RAM logging |

### 5.4 Bridge API (selection)
`/api/status`, `/api/hub`, `/api/weather`, `/api/media/*` (play, pause, next, seek, volume), `/api/yt/play`,
`/api/pc/*` (music, deck), `/api/music/list`, `/api/music/file`, `/api/tasks`, `/api/tasks/toggle`,
`/api/note`, `/api/quick`, `/api/focus/log`, `/api/mail`, `/api/mail/seen`, `/api/admin/quit` (127.0.0.1 only).
The full table is in the README.

---

## 6. Runtime View (key scenarios)

### 6.1 PC discovery and status
1. The tablet sends a UDP broadcast to 47016; the bridge replies with its name and IP.
2. Every 2 s, `PcBridge` calls `GET /api/status` on a `HandlerThread` and builds an immutable `Status`.
3. The UI thread receives it through a `Handler` and refreshes only the views that changed.
4. After 3 failures: "PC offline" state, retry every 5 s.

### 6.2 Checking a task (Outbox)
1. The user swipes a task right → animation and a 5 s "Undo".
2. After 5 s, the operation `{uuid, op: toggle, ...}` goes into the Outbox (`SharedPreferences`).
3. When the PC is reachable, `flushQueue` sends operations in order; the bridge checks `applied_ops.json` and applies only new ones.
4. The vault write is atomic (temp file + `os.replace`).

### 6.3 Weather when the PC is unreachable
1. The tablet always shows the cached forecast labelled "X min ago".
2. If the bridge has been unreachable for > 30 min, `WeatherStore.fetchDirect` calls Open-Meteo over HTTP, then over HTTPS with a TLS 1.2 socket factory.
3. The result is normalised to the same shape as the bridge response.

### 6.4 Rotation
1. The system reports an orientation change; the activity is **not** restarted (`configChanges`).
2. `onConfigurationChanged` → `Ui.init` → `buildUi()`; the root view measures the real space and rebuilds if needed (`Ui.setSize`).
3. `Ui.flip` turns two-column rows into columns; data is re-applied from the caches.

### 6.5 Radio with fallback URLs
1. `playRadio(i)` → `MediaPlayer.prepareAsync` + 15 s timeout.
2. Error or timeout → next URL in `urls`; if none is left, the station is marked `dead` (dimmed and skipped).
3. `WifiLock` and `PARTIAL_WAKE_LOCK` are held only while playing.

---

## 7. Deployment View

| Node | Installed | How |
|---|---|---|
| CMX Aquila tablet | `BentoHub16-nobt.apk` | `adb install -r` from the test script |
| Windows PC (PC) | BentoBridge in `%LOCALAPPDATA%\BentoBridge` + Python venv + autostart shortcut (`pythonw`) | `BentoBridge_Instaliraj.bat` |
| Build environment (Linux, cloud) | aapt, javac, dalvik-exchange, zipalign, apksigner, `android.jar` (API 23 as bootclasspath) | `./build.sh all` |
| GitHub | Source code and documentation | `git push` after every task |


---

## 8. Cross-cutting Concepts

### 8.1 UI in code and scaling
There are no XML layouts. `Ui.s(v)` converts design units (1024×720 landscape, 720×1024 portrait) to pixels.
The factor comes from the real size of the root view.

### 8.2 "Rustic Glass" visual language
- Background: 8 walnut planks with a grey undertone, generated in code (sine table, xorshift noise, seams,
  butt joints), 256×384 `RGB_565` (~196 KB), built once and shared across rotations.
- Time-of-day light (radial glow) + vignette; shaders are rebuilt once a minute.
- Cards: 3-colour vertical gradient (highlight → smoke → darker bottom), 1 px border, radius 24.
- Buttons: capsules. Night: dark walnut and amber.
- Manrope font (4 weights), subset to Latin + Latin Ext-A, tabular digits.

### 8.2a "Liquid Glass" visual language (v0.6.0, default)
- **Appearances:** Liquid Light (dark ink `#0B1A2E` on crystal-white glass over a blue fluid), Liquid Dark (white ink on smoked slate over a cobalt fluid), Night Amber (bedroom, dim amber only). Auto: day → light, night (sensor/sunset) → dark, night during 22–06 + `night_amber_clock` → amber.
- **Textures (`GlassBackdrop`, ~104 KB):** `sharp` 256×192 (portrait 192×256) RGB_565: vertical base + 5 orbs (t = 1 − d²/r²), Bayer 4×4 dither; `frost` 64×64: block average, 2× box blur, vibrancy 1.32. Rebuilt only on change; pixels rewritten into the same bitmap, no `recycle()`.
- **Card (`LiquidGlassDrawable`):** 1) downward shadow (hero cards and Z2 bars only), 2) frost `BitmapShader` mapped to the card position + 1.08× lens, 3) body + meniscus in one 4-stop gradient, 4) 1 px rim on pixel centres with a diagonal dual specular; 1 px bevel on hero cards. Switch `USE_SHADER_FROST`.
- **Bars and controls:** capsules within the v0.5 height; "droplet" under the active tab (independent edges, 240 ms, snaps on rotation); capsule sliders (no `clipPath`); press = 1 px settle.
- **Read-only preview:** `preview_mode light|dark|night|rustic|off` and `preview_font` for screenshots.
- **v0.6.1 colours and fonts:** Apple system colours (light: label `#1C1C1E`, blue `#007AFF`, green `#34C759`, red `#FF3B30`; dark: label `#FFFFFF`, secondary `#AEAEB2`, blue `#0A84FF`, green `#30D158`), neutral glass, Tahoe wallpapers. Fonts: Inter (closest to SF Pro; Inter Display for numerals), Manrope, JetBrains Mono NFM — Latin + Latin Ext-A subset, tabular digits, OFL.
- **Screensaver:** after 90 s; `screensaver` = night | always | off; amber on black at night, otherwise theme-matched (shares the backdrop bitmaps).

### 8.2b "Bento Glass" (v0.7.0, default)
- **Themes:** Bento Alabaster (light: backdrop `#EFECE6`→`#D8D3C9`, ink `#1C1B19`/`#57534E`/`#78716C`, sage accent `#2D6A4F`, terracotta state `#B45309`) and Bento Graphite (dark: `#171916`→`#0D0E0C`, ink `#F2EFE9`/`#A8A29E`, brass accent `#D4A359`, sage online `#6FA68A`). Auto: day Alabaster, night Graphite, bedtime Night Amber.
- **Tiers:** 1 = glass (`Ui.hero`: HUB weather, now-playing/player, settings group); 2 = flat surface (`Ui.flat`); 3 = containerless (text, 1 px `Ui.hairline`). Pills only for real switches/selectors.
- **Navigation and dock:** text + icon tabs, active with a 2 px accent underline; status (Wi-Fi, battery, PC) as plain text; 60-unit bottom dock, play without disc, thin slider.
- **Screens:** HUB (boxless clock, glass weather, hairline mail/tasks), AUDIO (player as hero), Settings (categories + spec-sheet diagnostics), FOCUS (boxless ring).

### 8.2c v0.7.1: backdrop, spacing, Mocha
- **Backdrop:** 256×192 fluid and 64×64 frost are ARGB_8888 without dithering; window `RGBA_8888`; orb falloff (1 − d²/r²)³. (565 + Bayer pattern showed as dots when upscaled 4×.)
- **Spacing (4-pt grid):** 4 · 8 · 12 · 16 · 20 · 24 · 32. Screen margin = card gutter = 16; card padding 20; title → content 12; rows 8; icon → text 8/12. Helpers `Ui.padScreen`, `Ui.padCard`, `Ui.gutter`.
- **Mocha** replaces Rustic (wood): `#2B211B`→`#15100D`, text `#F3E9DC`/`#C2B2A1`, copper accent `#D08A5C`, sage `#9DB48A`; Bento tiers.

### 8.2d v0.8.0: Tokyo Night and alarm
- **Tokyo Night** (`MODE_TOKYO`, `p.tiling`): folke/tokyonight "night" colours (`#1A1B26`, `#C0CAF5`, `#7AA2F7`, `#BB9AF7`, `#7DCFFF`, `#9ECE6A`, `#FF9E64`, `#F7768E`). Windows without glass, 0 radius, 8 gaps; 2 px focus border; i3bar-style bar (`1:hub`). Animations only in this theme: workspace transition (220 ms, `withLayer`) and "aurora" backdrop (3 × 128×128 ARGB blobs, sine paths, ~10 fps, no allocations in onDraw; paused in onPause and screensaver).
- **Alarm:** sources tone (4 built-in, PCM 22,050 Hz mono, ≈ 0.6 MB total), radio, rain. Tone plays through `AudioTrack` on STREAM_MUSIC (v0.8.1; STREAM_ALARM is inaudible on the tablet); volume 25 → 100 % over 90 s; radio error/timeout → tone. Snooze 9 min (separate PendingIntent), Dismiss (silences all sources).

### 8.3 Drawing performance
Zero allocations in `onDraw`; icon paths are built in `onSizeChanged` in pixel space; no `canvas.scale`
(HWUI 4.1), no blur and no `clipPath`.

### 8.4 Resilience and caching
Caches (`hub_cache`, `tasks_cache`, `mail_cache`, `weather_json`) live in `SharedPreferences`.
Every change goes through the UUID Outbox, and the bridge applies operations idempotently.

### 8.5 Security
- The bridge accepts only private LAN addresses and allow-listed commands.
- `/api/admin/quit` works only from `127.0.0.1`.
- Music is served only from `music_dir`, with a path-traversal check.
- The user enters the Gmail password; `config.json` is not in git and the password is never logged.
- Debloat is a list only; nothing is disabled automatically.

### 8.6 Flavors without Gradle
`build.sh nobt|bt|all` merges `android/src/main/java/` with `android/src/nobt/java/` or `android/src/bt/java/`, adds the BT permission to the manifest only
for `bt`, and generates `BuildConfig` (`HAS_BLUETOOTH`, `FLAVOR`, `VERSION`).

### 8.7 Build chain
`aapt` → `javac` (Java 7 syntax) → `api16_audit.py` (`javap -c -p` + deny-list; the build fails on any hit)
→ `dalvik-exchange` → `zipalign` → `apksigner` (v1 + v2).

### 8.8 Testing
`test-radio-alarm.bat` (one double-click, ~9 min):
- installs the bridge and connects ADB;
- tests the radio streams from the PC and installs the APK;
- screenshots all 6 screens in landscape and portrait;
- plays Serbian stations on the tablet and checks logcat;
- collects `meminfo`, `gfxinfo` and `top`;
- restores the rotation setting.


---

## 9. Architecture Decisions (ADR)

| ID | Decision | Rationale | Consequence |
|---|---|---|---|
| ADR-01 | No Gradle; hand-made build chain | Gradle/Maven unavailable in the environment; small project | Fast builds; API audit via `javap` instead of lint |
| ADR-02 | UI in code, no XML layouts | Faster start-up, fewer objects, easy rotation | More Java code; helper factories in `Ui` |
| ADR-03 | PC as the audio hub | The tablet has no BT (`pm list features`) | Tablet is a remote control + its own TAB audio |
| ADR-04 | Bridge in Python | Access to Windows APIs, fast development | RAM kept low by lazy module loading |
| ADR-05 | Procedural wood, glass without blur | Mali-400 and 512 MB RAM | ~196 KB instead of large images; "glass" from gradients |
| ADR-06 | UUID Outbox | Changes must be neither lost nor duplicated | The bridge keeps `applied_ops.json` |
| ADR-07 | Weather on the bridge over raw HTTP | `urllib`/`ssl` add ~5 MB of RAM | HTTPS only as a fallback |
| ADR-08 | Rotation by rebuilding the UI + `Ui.flip` | No activity restart and no duplicate layouts | One code path for both orientations |
| ADR-09 | Radio with multiple URLs and auto-skip | Stations change addresses; Android 4.1 handles HLS poorly | HTTP MP3/AAC only; dead stations dimmed |
| ADR-10 | "Refracted" glass via a `BitmapShader` of a tiny frost texture + vibrancy, no blur | Mali-400 cannot afford real blur; a 64×64 texture is 8 KB and GPU filtering is free | Liquid Glass look in ≤ 4 passes; `USE_SHADER_FROST` switch as fallback (gradient only) |

---

## 10. Quality Requirements (scenarios and measurements)

| Scenario | Expected | Measured |
|---|---|---|
| All screens + radio + ambient | PSS < 30 MB | **~11.4 MB PSS**, heap ~7 MB |
| App start-up | < 3 s | ~1.2 s |
| PC discovery | < 30 s | ~10 s |
| Offline operation | All screens from cache | Confirmed (v0.4.0 offline test) |
| CPU while radio plays | < 25 % | ~10 % |
| Bridge RAM | ≤ 30 MB | 18.9 MB at start, 24.3 MB after weather fetch → fixed in v0.5.1, awaiting confirmation |
| API 16 compatibility | 0 forbidden calls | 521 (nobt) / 528 (bt) references, 0 forbidden |

---

## 11. Risks and Technical Debt

| Risk | Impact | Mitigation |
|---|---|---|
| Radio stations change URLs | Station stops working | Fallback URLs, auto-skip, tested in every release |
| HTTPS on Android 4.1 | Some sources unreachable | Plain HTTP where possible; TLS 1.2 factory for weather |
| Obsidian vault not found | Empty tasks and note | Correct path needed in `config.json` (open) |
| Loss of the signing key | App cannot be updated without uninstalling | Key kept outside git, in `Downloads\BentoHub16` |
| Bridge RAM above 30 MB | Budget exceeded | Lazy loading, HTTP without `ssl`; measured in every test |
| Mali-400 `BitmapShader` artefacts on rounded cards | Glass looks dirty | `USE_SHADER_FROST = false` (gradient only) |
| HWUI 4.1 path cache | Stale icon image after a size change | New `Path` on every change (never in `onDraw`) |

---

## 12. Glossary

| Term | Meaning |
|---|---|
| API 16 | Android 4.1 (Jelly Bean) |
| BentoBridge | Companion Python program on the PC |
| Outbox | Queue of tablet changes waiting for the PC; each has a UUID |
| SMTC | Windows System Media Transport Controls (what is playing on the PC) |
| MCI | Windows Media Control Interface (file playback) |
| PSS | Proportional Set Size: Android process memory measure |
| nobt / bt | Flavor without / with Bluetooth |
| Design unit | Length unit scaled to the screen (`Ui.s`) |
| Rustic Glass | Visual style: walnut wood + frosted glass |
| ADR | Architecture Decision Record |

---

## Appendix A: Release history

| Version | Contents |
|---|---|
| 0.1.x | Phase 1: Bento UI, FOCUS, settings, system functions |
| 0.2.x | AUDIO tab as a PC remote; BentoBridge; confirmed on device |
| 0.3.0 | Live weather, Obsidian, Gmail, autostart |
| 0.4.0 | nobt/bt, direct weather, 24 h chart, auto night, TAB audio, PC Deck, swipe, FOCUS log, briefing; test passed |
| 0.5.0 | Rustic Glass, rotation, radio with fallback URLs; rotation confirmed |
| 0.5.1 | Real height in portrait, smoked glass, 32 stations, bridge weather without `ssl` |
| 0.5.2 | Top bar: battery level instead of temperature (temperature only as a ≥ 40 °C warning) |
| 0.5.3 | Alarm, one-tap daily note, Google Calendar, deadlines, FOCUS statistics; portrait icon fixes |
| 0.5.4 | Player on a worker thread (Amlogic AmSuperPlayer blocks), bottom-bar icons and FOCUS in portrait |
| 0.6.0 | Liquid Glass: Light + Dark + Night Amber, Rustic kept; frost `BitmapShader`, droplet tab, Control Center sliders, Theme/Appearance |
| 0.6.1 | Apple colours, fonts Inter / Manrope / JetBrains Mono NFM, theme-matched screensaver |
| 0.6.2 | Tabs with icons and Apple colours, tinted droplet, screensaver row in Settings, night by sunset (no light sensor) |
| 0.6.3 | Fullscreen with root (SystemUI), less bridge internet traffic (20/10/30 min, gzip, 304, byte counter) |
| 0.6.4 | Test: tablet has no root (bar stays); sliders ≤ 24 units, blue fill in light appearance |
| 0.9.1 | MIT licence; night mode Auto (sensor: light + brightness; no sensor: sunset); briefing auto-close 60 s |
| 0.9.0 | v1.0 prep: pass 3 + UI design review (scrolling, portrait hub, no jargon, calm bar) |
| 0.8.2 | UI pass 2 (7/5 grid, heading scale, scrolling, empty states) + optimisation (UI leak, dead code) |
| 0.8.1 | Alarm on STREAM_MUSIC, ringing screen, UI pass (legibility, scrolling, empty states) |
| 0.8.0 | Tokyo Night (i3/Wayland, live backdrop) + alarm with built-in tones, snooze/dismiss |
| 0.7.1 | Smooth backdrop (ARGB_8888), single spacing scale, Mocha replaces wood |
| 0.7.0 | Bento Glass (Alabaster + Graphite), 3 surface tiers, calm navigation and dock, reorganised Settings |

## Appendix B: Document history

| Version | Date | Change |
|---|---|---|
| 1.0 | 2026-12-21 | First version using the arc42 template (replaces `KAKO_JE_NAPRAVLJENO.md`) |
| 1.1 | 2026-12-21 | v0.5.3: FR-11–FR-14, calendar, alarm, bridge RAM target 30 MB |
| 1.2 | 2026-12-21 | v0.6.0: Liquid Glass (8.2a), ADR-10, `PlaceholderScreen` removed |
| 1.3 | 2026-12-21 | v0.6.1: Apple colours, fonts, screensaver |
| 1.9 | 2026-12-21 | v0.9.0 |
| 1.8 | 2026-12-21 | v0.8.2 |
| 1.7 | 2026-12-21 | v0.8.1 |
| 1.6 | 2026-12-21 | v0.8.0 (8.2d) |
| 1.5 | 2026-12-21 | v0.7.1 (8.2c) |
| 1.4 | 2026-12-21 | v0.7.0: Bento Glass (8.2b) |
