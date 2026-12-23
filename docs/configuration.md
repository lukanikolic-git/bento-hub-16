# Configuration

## BentoBridge: `config.json`

BentoBridge reads `config.json` from its own folder (`%LOCALAPPDATA%\BentoBridge` after installation). On
first start the file is created from `config.example.json`; on later starts missing keys are added with
default values and existing values are kept. The file can contain a mail password, so it is excluded from git
and its secrets are never written to the log.

Example (placeholder values):

```json
{
  "location": { "name": "Belgrade", "lat": 44.8125, "lon": 20.4612 },
  "vault_path": "C:/path/to/your/vault",
  "daily_dir": "daily",
  "daily_name": "%Y-%m-%d.md",
  "inbox_dir": "inbox",
  "gmail": { "user": "you@example.com", "app_password": "" },
  "gmail_allow_mark_read": false,
  "calendar_ics": "",
  "music_dir": "%USERPROFILE%\\Music"
}
```

| Key | Type | Default | Description |
|---|---|---|---|
| `location` | object | empty | `name` (display name), `lat`, `lon` in decimal degrees. Used for weather, sunrise and sunset. |
| `vault_path` | string | empty | Path to the Obsidian vault. If it does not exist, the bridge searches common folders for a directory that contains `.obsidian` and retries every minute. |
| `daily_dir` | string | `daily` | Folder of daily notes, relative to the vault. |
| `daily_name` | string | `%Y-%m-%d.md` | File name pattern of daily notes (`strftime`). |
| `inbox_dir` | string | `inbox` | Folder for quick notes from the tablet. |
| `gmail.user` | string | empty | Gmail address. Leave empty to disable mail. |
| `gmail.app_password` | string | empty | A Gmail app password (requires 2-step verification). Never your account password. |
| `gmail_allow_mark_read` | bool | `false` | When `true`, hiding a message on the tablet marks it as read. Otherwise mail is only read. |
| `calendar_ics` | string | empty | Private iCal address of a Google Calendar (**Settings → Integrate calendar → Secret address in iCal format**). |
| `music_dir` | string | `%USERPROFILE%\Music` | Music folder for the PC player and for streaming files to the tablet. Environment variables are expanded. |

### Setting the location

```
python bento_config.py set-location "Belgrade"
```

The command looks up the place name and writes `location` with its coordinates. Restart the bridge afterwards.
You can also edit `lat` and `lon` by hand.

### Network usage

The bridge is designed to use little internet traffic: weather every 20 minutes over plain HTTP, mail every
10 minutes, calendar every 30 minutes with gzip and conditional requests. Traffic between tablet and PC stays
on the local network.

## Obsidian conventions

| Item | Format |
|---|---|
| Daily note | `<daily_dir>/<daily_name>`, for example `daily/2026-12-24.md` |
| Template for a new daily note | The template configured in Obsidian's daily notes plugin, or a file matching `templates/*daily*` |
| Quick notes | Appended to `<inbox_dir>/YYYY-MM-DD-tablet.md` |
| Tasks | `- [ ]` and `- [x]` lines in today's note and the inbox |
| Next event | Earliest of the calendar's next event and an open task with a time: `- [ ] 14:00 Meeting` |
| Deadlines | Open tasks anywhere in the vault with `📅 2026-12-24`, `due:: 2026-12-24` or `rok: 2026-12-24` |
| Focus log | `- [f] 25m <task>` lines written to the daily note after a focus session |

The bridge only creates new files or changes a single task line. Existing notes are never rewritten.

## Tablet settings

All app settings are on the **Settings** screen and are stored on the tablet.

| Group | Options |
|---|---|
| Appearance and display | Language (English, Serbian), theme (Bento Glass, Liquid Glass, Mocha, Tokyo Night), appearance (auto, light, dark), font (Inter, Manrope, JetBrains Mono), night mode (auto by light sensor, auto by sunset, on, off), screensaver (at night, always, off), pixel shift, keep screen on |
| Sound and alarm | Alarm time, days, source (built-in tone, radio station, rain), test playback |
| System | Kiosk (home screen) mode, return to Hub after inactivity, device diagnostics |

On first start, night mode is set to automatic: devices with a light sensor follow room light and adjust screen
brightness; devices without one switch at local sunset.
