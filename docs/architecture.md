# Architecture

Bento Hub 16 has two parts: an Android app that runs on the tablet and BentoBridge, an optional Python
companion that runs on a Windows PC in the same local network. The tablet is a thin, always-on client; the
PC does the work that needs Windows APIs, local files or authenticated network access.

```
Tablet (Android 4.1+, Java 7)                          Windows PC (Python 3.12)
┌───────────────────────────────┐  UDP 47016 broadcast  ┌──────────────────────────────┐
│ MainActivity (single activity)│ ── BENTO_DISCOVER ──▶ │ BentoBridge                  │
│  ├─ TopBar / AudioBar         │ ◀─ {"port":47017} ─── │  ├─ UDP discovery            │
│  ├─ Hub, Tasks, Notes, Audio, │                       │  ├─ HTTP API (LAN only)      │
│  │  Focus, Settings screens   │  HTTP 47017 (JSON)    │  ├─ Media: SMTC, Core Audio, │
│  ├─ sync/PcBridge (worker)    │ ── /api/status 2 s ─▶ │  │  MCI player               │
│  ├─ weather/WeatherStore      │ ── /api/hub ───────▶  │  ├─ Obsidian vault           │
│  └─ sys/ alarm, night, idle,  │ ── /api/cmd/... ───▶  │  ├─ Gmail (IMAP)             │
│     battery, connectivity     │                       │  ├─ Google Calendar (ICS)    │
└──────────────┬────────────────┘                       │  └─ Weather (Open-Meteo)     │
               │ direct fallback                        └──────────────────────────────┘
               ▼
   Open-Meteo (weather), HTTP radio streams
```

## Components

### Android app (`src/android`)

| Package | Responsibility |
|---|---|
| `ui` | `MainActivity`, the six screens, top bar and audio dock, night clock, briefing, `Palette` (themes), `Ui` (scaling, spacing, component factories), `TimeFmt` |
| `views` | Custom Canvas views: icons, weather chart, focus ring, swipe rows, sliders, toggles, backgrounds, glass drawable |
| `weather` | Forecast model, cache, Serbian advice text, direct Open-Meteo fetch |
| `audio` | Radio and local playback with URL fallback, ambient synthesizer, alarm tones, audio device hooks |
| `sync` | `PcBridge`: discovery, HTTP client on a `HandlerThread`, outbox, caches |
| `sys` | Night controller (light sensor or sunset), pixel shifter, idle watcher, battery and connectivity monitors, alarm clock and receiver |
| `data` | Preferences, focus timer, daily note |

The app id is `io.github.bentohub`. One universal APK covers every supported device; Bluetooth and the light
sensor are used when present and are not required.

### BentoBridge (`src/bridge`)

| Module | Responsibility |
|---|---|
| `bento_bridge.py` | HTTP server and router, UDP discovery reply, LAN filter, single instance, memory logging |
| `media_pc.py` | SMTC (now playing), Core Audio volume and mute, MCI music player, PC actions (lock, screen off, sleep), CPU and RAM stats |
| `bento_weather.py` | Open-Meteo over plain HTTP, HTTPS only as a fallback |
| `bento_vault.py` | Obsidian daily note, tasks, quick notes, deadlines, focus log; atomic and idempotent writes |
| `bento_mail.py` | Gmail over IMAP (`BODY.PEEK`, mail is not marked as read by default) |
| `bento_calendar.py` | ICS parser with recurrence rules (RRULE, EXDATE) and next-event lookup |
| `bento_config.py` | Defaults, `config.json` merging, `set-location` command |
| `bento_mem.py` | Process memory and daily network byte counter |

## Data flow

1. **Discovery.** The tablet broadcasts `BENTO_DISCOVER` on UDP 47016; the bridge replies with its name and
   HTTP port. A manual address can also be set over ADB (`SET_BRIDGE` broadcast).
2. **Status.** Every 2 seconds `PcBridge` requests `/api/status` on a worker thread and hands an immutable
   snapshot to the UI thread, which redraws only views that changed. After three failures the app shows the
   PC as offline and retries every 5 seconds.
3. **Hub data.** `/api/hub` bundles weather, mail summary, the daily note preview, open tasks, the next event,
   deadlines and weekly focus totals.
4. **Changes from the tablet** (task toggles, quick notes, focus log entries) are written to an outbox with a
   UUID per operation. When the PC is reachable the queue is flushed in order; the bridge records applied
   UUIDs so each change is applied exactly once. Vault writes are atomic (temporary file and replace).
5. **Offline.** All screens render from `SharedPreferences` caches. If the bridge is unreachable for more than
   30 minutes, the tablet fetches weather from Open-Meteo directly.

## HTTP API overview

The bridge listens on port 47017 and accepts requests only from private, loopback and link-local addresses.
Commands are matched against a fixed allow-list.

| Method | Path | Purpose |
|---|---|---|
| GET | `/api/status` | Now playing, volume, mute, bridge memory, PC stats, capabilities |
| GET | `/api/hub` | Weather, mail summary, vault summary, next event, deadlines, focus week, calendar |
| GET | `/api/notes/today` | Full daily note and today's quick notes |
| GET | `/api/tasks` | Open and completed tasks |
| GET | `/api/mail` | Unread messages |
| GET | `/api/music/list` | Music library from `music_dir` |
| GET | `/api/music/file?path=` | Stream a file from `music_dir` (path traversal is rejected) |
| POST | `/api/cmd/{playpause,next,prev,volup,voldown,mute}` | Media control |
| POST | `/api/volume/{0-100}` | System volume |
| POST | `/api/seek` | Seek in the current track |
| POST | `/api/open/{spotify,youtube,music}` | Open a media source on the PC |
| POST | `/api/yt/play` | Search and play on YouTube |
| POST | `/api/pc/play` | Play files with the built-in PC player |
| POST | `/api/pcdeck/{lock,screenoff,sleep}` | PC actions |
| POST | `/api/notes/quick` | Append a quick note to the vault inbox |
| POST | `/api/tasks/toggle` | Complete or reopen a task |
| POST | `/api/daily/create` | Create today's note from the vault template |
| POST | `/api/focus/log` | Record a finished focus session |
| POST | `/api/mail/seen` | Mark a message as read (only if enabled in config) |
| POST | `/api/admin/quit` | Stop the bridge (accepted only from the local machine) |

## Design decisions

| Decision | Rationale |
|---|---|
| **No Gradle.** The APK is built by `scripts/build-apk.sh` with `aapt`, `javac`, `dalvik-exchange`, `zipalign` and `apksigner`. | Small codebase, fast builds, no plugin or dependency drift, and a toolchain that still targets API 16. |
| **API 16 audit.** `scripts/tools/api16-audit.py` lists every Android and Java reference with `javap` and fails the build on a deny-list of API 17+ calls. | The code compiles against a newer `android.jar`, so the compiler alone cannot catch calls that crash on Android 4.1. |
| **No libraries.** Plain Android SDK and Java 7 syntax; no AndroidX, Material, RecyclerView, OkHttp or Play Services. | Libraries no longer support API 16 and would cost memory on 512 MB devices. |
| **UI built in code.** No XML layouts; `Ui.s()` scales design units (1024×720 landscape, 720×1024 portrait) to the real view size. | Faster start-up, fewer objects, one code path for both orientations (`Ui.flip()` turns rows into columns). |
| **Rotation without restart.** `configChanges` keeps the activity alive and the UI is rebuilt from caches. | No reload of data, no flicker on slow devices. |
| **Glass without blur.** Glass is drawn with gradients and a 64×64 frost texture through a `BitmapShader`. | Real blur and `clipPath` are too slow on Mali-400 class GPUs. |
| **PC as the hub for authenticated data.** Gmail, calendar, vault and media live on the PC. | Keeps credentials off the tablet and avoids TLS limitations of Android 4.1. |
| **Plain HTTP for weather on the bridge.** | Loading Python's `ssl` module costs about 5 MB of RAM; HTTPS is kept as a fallback. |
| **All audio on `STREAM_MUSIC`.** | `STREAM_ALARM` is nearly inaudible on some older tablets; the alarm must always be heard. |
| **Alarm never silent.** If a radio stream fails or times out, a built-in tone plays instead. | Reliability over features. |
| **UUID outbox.** | Changes are neither lost nor duplicated when the PC is offline. |

## Measured performance

Measured on a reference tablet: Android 4.1.1, dual-core Cortex-A9, Mali-400, 1024×768, 512 MB RAM.

| Metric | Value |
|---|---|
| App memory (PSS), all screens, radio playing | about 17 MB (budget 30 MB); Java heap about 8.5 MB (budget 25 MB) |
| Cold start | about 1.2 s |
| PC discovery | about 10 s |
| CPU idle / radio playing | about 1–3 % / about 10 % |
| CPU with the animated Tokyo Night background | about 8 % |
| View count after UI optimisation | 1,283 (from 1,706) |
| BentoBridge memory | about 19 MB at start, 23–24 MB in use (target 30 MB, hard limit 50 MB) |
| APK size | about 1 MB, including fonts and alarm tones |

### Internet traffic of the bridge

| Source | Interval | Estimated per day |
|---|---|---|
| Weather (Open-Meteo, plain HTTP) | 20 min | about 0.4 MB |
| Gmail (IMAP, if configured) | 10 min | about 1–3 MB |
| Google Calendar (ICS, gzip, conditional GET) | 30 min | 0–2 MB (0 when unchanged) |
| Tablet to bridge | 2 s | local network only |
| Radio on the tablet | while playing | about 58 MB per hour at 128 kbps |

`bridge.log` records the bridge's internet usage for the current day every 10 minutes.
