# Installation

This guide covers the tablet app, ADB over Wi-Fi and the BentoBridge companion on Windows.

## 1. Prepare the tablet

1. Open **Settings → About tablet** and tap **Build number** seven times to unlock developer options.
   On Android 4.1 the developer options may already be visible.
2. Open **Settings → Developer options** and enable **USB debugging**.
3. Optional: enable **Stay awake** (screen stays on while charging). The app also keeps the screen on while it
   is in the foreground.
4. Optional: if you want to sideload without a PC, enable **Settings → Security → Unknown sources**.

## 2. Install the app

1. Download `bento-hub-16-en.apk` from the project's GitHub Releases page.
2. Install [Android platform tools](https://developer.android.com/tools/releases/platform-tools) and make sure
   `adb` is on your `PATH`.
3. Connect the tablet over USB and accept the debugging prompt on the tablet.
4. Install or upgrade:
   ```
   adb install -r bento-hub-16-en.apk
   ```
   `-r` keeps app data when upgrading. On Windows, `scripts\windows\install-app.bat` does the same and looks
   for the APK next to the script or in the `build` folder.

Upgrades work in place only when the new APK is signed with the same key as the installed one.

## 3. ADB over Wi-Fi (optional)

After the first USB connection you can install and test without a cable.

1. Connect the tablet over USB.
2. Find the tablet's address:
   ```
   adb shell ip -f inet addr show wlan0
   ```
3. Switch ADB to TCP mode and connect (replace `<tablet-address>`):
   ```
   adb tcpip 5555
   adb connect <tablet-address>:5555
   ```
4. Unplug the cable. `adb devices` should list the tablet.

On Windows, `scripts\windows\connect-tablet-wifi.bat` performs these steps: it reads the address over USB or
asks for it, and saves it locally in `tablet_ip.txt` (ignored by git). ADB over Wi-Fi must be enabled again with
USB after the tablet restarts.

## 4. Install BentoBridge on Windows

1. Install [Python 3.12](https://www.python.org/downloads/windows/) and enable **Add python.exe to PATH**.
2. Run `scripts\windows\install-bridge.bat`. The script:
   - copies the bridge to `%LOCALAPPDATA%\BentoBridge`,
   - creates a virtual environment and installs `requirements.txt`,
   - adds a hidden autostart entry for the current user,
   - starts the bridge.

   An existing `config.json` in the install folder is never overwritten.
3. Allow Python through Windows Firewall on **private** networks when prompted. The bridge needs UDP 47016 and
   TCP 47017.
4. Set your location (see [configuration.md](configuration.md)) and restart the bridge.

### Bridge scripts

| Script | Purpose |
|---|---|
| `install-bridge.bat` | Install or update the bridge and enable autostart |
| `stop-bridge.bat` | Stop the running bridge; autostart stays enabled |
| `autostart-on.bat` | Enable autostart and start the bridge |
| `autostart-off.bat` | Disable autostart and stop the bridge |
| `run-bridge-console.bat` | Run the bridge in a console window from the repository, for debugging |

## 5. First run

1. Open **Bento Hub 16** on the tablet.
2. With the bridge running, the top bar shows the PC as online within about 10 seconds.
3. Optional: in **Settings**, enable kiosk mode to make the app the home screen. Pressing Home then returns to
   the dashboard. Disable it in the same place.

## Troubleshooting

| Symptom | Check |
|---|---|
| PC stays offline | Tablet and PC are on the same network; Windows Firewall allows Python on private networks; the network profile is **Private**; the bridge is running (`run-bridge-console.bat` shows the log). |
| Guest or isolated Wi-Fi | Client isolation blocks UDP discovery. Use a normal network, or set the bridge address over ADB (see below). |
| `INSTALL_FAILED_UPDATE_INCOMPATIBLE` | The installed app was signed with a different key. Uninstall it first (app data is lost). |
| No weather | Check `location` in `config.json`. Without the bridge the tablet fetches weather directly after 30 minutes. |
| Empty notes and tasks | Check `vault_path`. The bridge log states why a vault could not be opened. |
| Alarm too quiet | The alarm uses the media volume; raise the media volume on the tablet. |
| Radio station does not play | Stations change addresses; the app tries fallback URLs and dims stations that fail. |

To set the bridge address manually when UDP discovery is blocked (replace `<pc-address>` with the PC's LAN
address):

```
adb shell am broadcast -a io.github.bentohub.SET_BRIDGE --es host <pc-address> --ei port 47017
```

Bridge logs are written to `bridge.log` in the install folder.
