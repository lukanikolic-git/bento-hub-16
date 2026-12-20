# Bento Hub 16

Zidni/stoni "Glance" hub za **CMX Aquila 080-0508** (Android 4.1.1, API 16, 1024×768, 512 MB RAM).
Čista Java 7, bez AndroidX/Gradle-a, proceduralne ikonice, font Manrope.

## Struktura
| Folder | Sadržaj |
|---|---|
| `src/io/github/bentohub/ui` | Activity, ekrani (HUB, BELEŠKE, AUDIO, FOKUS, Podešavanja), paleta, Ui pomoćnik |
| `src/.../views` | Custom View-ovi bez alokacija u `onDraw` (ikonice, prsten, prekidač, traka) |
| `src/.../sys` | Baterija (40 °C upozorenje), Wi-Fi/BT, pixel-shift, auto-povratak u HUB (90 s) |
| `src/.../sync` | `PcBridge` klijent (UDP otkrivanje + HTTP) |
| `src/.../audio` `weather` `data` | Audio kontroler, model vremena (Beograd), podešavanja, FOKUS tajmer |
| `bridge/` | **BentoBridge** (Python, Windows): Spotify / YouTube / lokalna muzika daljinski |
| `win/` | `Faza1.bat` (dijagnostika + test), `Test.bat` (brzi test), `PCBridge.bat` |

## Build (Linux)
```
sudo apt install aapt dalvik-exchange apksigner zipalign android-sdk-platform-23
./build.sh
```
Ključ za potpisivanje (`bento.jks`) **nije** u repou: bez istog ključa `adb install -r` ne može da ažurira aplikaciju.

## Hardver (izmereno)
Amlogic Meson6 (2× Cortex-A9), Mali-400, 428 MB RAM, heap limit 48 MB, 160 dpi.
**Nema Bluetooth** → zvuk ide sa PC-a, tablet je daljinski preko BentoBridge-a.

## Faze
- [x] Faza 1: UI, sistemske funkcije, PC audio kontroler (u verifikaciji)
- [ ] Faza 2: live vreme (Beograd)…
