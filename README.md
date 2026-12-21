# Bento Hub 16

**Glance hub za zid i sto, napravljen za stari Android 4.1 tablet.** Bento kartice, veliki sat čitljiv sa 3–4 m,
FOKUS tajmer, a tablet je i daljinski za muziku na PC-u (Spotify, YouTube, lokalna muzika).

> Ciljni uređaj: **CMX Aquila 080-0508**, Android 4.1.1 (API 16), 1024×768, 512 MB RAM, **bez Bluetooth-a**.
> Ceo projekat (kod, build, testovi na uređaju) radi developer; korisnik ne piše kod.

![status](https://img.shields.io/badge/faza%201-zavr%C5%A1ena-brightgreen) ![v070](https://img.shields.io/badge/v0.7.0-Bento%20Glass%20%C2%B7%20test%20na%20ure%C4%91aju-orange) ![api](https://img.shields.io/badge/minSdk-16-blue) ![ram](https://img.shields.io/badge/RAM-~11.5%20MB%20PSS-brightgreen)

---

> 📄 **Tehnička specifikacija:** [srpski](docs/BentoHub16_Tehnicka_Specifikacija_SR.md) · [English](docs/BentoHub16_Technical_Specification_EN.md)

## Šta radi

> **v0.7.0 — Bento Glass (podrazumevano):** dve nove mirne teme bez plave i ljubičaste — **Bento Alabaster** (topli kamen
> i mastilo, akcent žalfija) i **Bento Graphite** (dimljeni grafit i mesing); treća tema je **Mocha** (v0.7.1, umesto drveta). Hijerarhija u 3 nivoa: staklo samo za
> glavne zone (vreme, plejer, grupa podešavanja), ravne površine za sekundarno, a sve ostalo bez okvira (tekst + linija
> od 1 px). Tema se bira u Podešavanjima: Bento Glass → Liquid Glass → Mocha → Tokyo Night; fontovi ostaju izborni.
>
> **v0.6.0 — Liquid Glass:** nova podrazumevana tema po uzoru na iPadOS 26 / macOS Tahoe, u **svetlom i tamnom** izgledu
> (Podešavanja → Izgled: Auto / Svetli / Tamni) plus **Night Amber** za spavaću sobu. Fluid pozadina sa orbovima
> (256×192, Bayer dither) i „prelomljeno" staklo preko male frost teksture (64×64 + vibrancy) kroz `BitmapShader` —
> bez blur-a. Plutajuće kapsule za gornju i donju traku, bela „kap" ispod aktivnog taba, klizači kao u Control Center-u.
> **Rustic Glass** ostaje izbor u Podešavanjima → Tema.
>
> **v0.5.0:** izgled **„Rustic Glass"** (daske oraha sa sivim podtonom generisane kodom + kartice kao matirano staklo,
> dugmad kapsule — inspiracija macOS Tahoe / Liquid Glass, bez skupog zamućenja), **rotacija** (horizontalno i uspravno,
> bez restartovanja ekrana), **32 radio stanice** (domaće prve: Banker, Karolina, TDI, Naxi + 15 Naxi kanala, Play, Hit FM,
> Lola, JAT, Cool, Nostalgija, Super FM, Studio B, Nisville) sa rezervnim URL-ovima i automatskim preskakanjem
> stanica koje ne rade.
>
> **v0.4.0 (RC):** dve varijante (`nobt` za CMX Aquila, `bt` za tablete sa Bluetooth-om), ZADACI tab (swipe zadaci + Gmail sa „Poništi“),
> TAB audio (lokalna muzika, HTTP radio, ambijent Kiša/Braon šum/Vetar, sleep tajmer) koji radi i bez PC-a, PC muzika preko MCI-ja,
> YouTube pretraga, Mini PC Deck (zaključaj/ekran/sleep/mute + CPU/RAM), 24 h graf vremena sa savetom, direktno vreme kad PC nije tu > 30 min,
> auto noćni režim po senzoru svetla (topli noćni sat), jutarnji brifing, FOKUS sa „SADA“ zadatkom i upisom u Obsidian, Outbox (UUID) za sve izmene.

| Ekran | Sadržaj |
|---|---|
| **HUB** (2×2 Bento) | Veliki sat + datum + **„Sledeće:“ iz Obsidiana**, **live vreme za Beograd** (temp, osećaj, min/max, vlaga, vetar, izlazak/zalazak), **današnja dnevna beleška**, **Gmail (nepročitani + naslov)** i **zadaci danas** + brzi FOKUS |
| **AUDIO** | Daljinski za PC: Spotify / YouTube / Lokalna muzika, „Sada svira“, play/pauza/napred/nazad, jačina, mute |
| **FOKUS** | Prsten napretka, 15 / 25 / 50 min, Start/Pauza/Reset, zvučni signal na kraju |
| **BELEŠKE** | Današnja Obsidian dnevna beleška + **brza beleška** sa tableta → `inbox/YYYY-MM-DD-tablet.md` (red čekanja dok je PC offline) |
| **Podešavanja** | Noćni režim, pixel-shift, auto-povratak, ekran uvek uključen, kiosk; info o uređaju |
| **Donja traka** | Uvek vidljiv daljinski za PC muziku (na svim ekranima) |
| **Gornja traka** | Tabovi + bedževi: Wi-Fi, BT, temperatura baterije, PC: Online/Offline, noć, podešavanja |

**Sistemske funkcije**
- `FLAG_KEEP_SCREEN_ON`, prikaz preko lock screen-a (`SHOW_WHEN_LOCKED` + `DISMISS_KEYGUARD` + `TURN_SCREEN_ON`)
- **Pixel-shift** 1–2 px svaka 3 minuta (zaštita panela)
- **Baterija**: temperatura iz `ACTION_BATTERY_CHANGED`, upozorenje iznad **40 °C**
- **Auto-povratak u HUB** posle 90 s bez dodira (osim dok traje FOKUS)
- **Noćni režim**: topli ćilibar akcenat + osvetljenost 20 %
- **Kiosk**: `activity-alias` sa `CATEGORY_HOME`, podrazumevano isključen, pali se iz Podešavanja
- Pozadina: atmosferični gradijent po dobu dana, preračunava se **jednom u minutu**

## Arhitektura

```
Tablet (Android 4.1, Java 7)                         Windows PC (Python 3.12)
┌──────────────────────────────┐   UDP 47016 broadcast   ┌──────────────────────────────┐
│ MainActivity                 │ ─── BENTO_DISCOVER ───▶ │ BentoBridge                  │
│  ├─ TopBar / AudioBar        │ ◀── {"port":47017} ──── │  ├─ UDP otkrivanje           │
│  ├─ HubScreen  FocusScreen   │                          │  ├─ HTTP API (LAN-only)      │
│  ├─ AudioScreen Settings     │   HTTP 47017 (2 s poll)  │  ├─ SMTC (pywinrt) → Spotify, │
│  └─ sync/PcBridge (worker)   │ ──── /api/status ─────▶ │  │   YouTube u browseru, plejeri│
│ sys/ Battery, Connectivity,  │ ──── /api/cmd/... ────▶ │  ├─ pycaw → jačina / mute     │
│      PixelShifter, Idle      │                          │  └─ fallback: medijski tasteri│
└──────────────────────────────┘   adb broadcast (USB)   └──────────────────────────────┘
                                  SET_BRIDGE (rezerva)
```

### Paketi (`src/io/github/bentohub`)
| Paket | Uloga |
|---|---|
| `ui` | `MainActivity`, ekrani, `Palette` (dan/noć), `Ui` (dizajn jedinice 1024×720 → `s()`), `TimeFmt` (srpski, Europe/Belgrade) |
| `views` | Custom View-ovi bez alokacija u `onDraw`: `IconView` (28 proceduralnih ikonica), `TightText`, `RingView`, `ToggleView`, `LevelBar`, `BackgroundView` |
| `sys` | `BatteryMonitor`, `ConnectivityMonitor`, `PixelShifter`, `IdleWatcher` |
| `sync` | `PcBridge` (UDP otkrivanje + HTTP na `HandlerThread`-u, nepromenljiv `Status` ka UI-ju), `BridgeConfigReceiver` |
| `audio` | `AudioController` (tekstovi stanja) |
| `weather` | `WeatherInfo` (Beograd 44.8040, 20.4651; WMO kodovi) — live podaci u Fazi 2 |
| `data` | `Prefs`, `FocusTimer`, `DailyNote` |

### BentoBridge HTTP API (`bridge/bento_bridge.py`)
| Metoda | Putanja | Opis |
|---|---|---|
| GET | `/api/status` | `{name, media:{has,title,artist,source,playing}, volume, muted, mem_mb, caps}` |
| GET | `/api/hub` | Vreme (Open-Meteo), Gmail (IMAP, samo čitanje), Obsidian: pregled beleške, zadaci, „Sledeće:“ |
| GET | `/api/notes/today` | Cela današnja dnevna beleška + brze beleške sa tableta |
| POST | `/api/notes/quick` | `{"text": "..."}` → dopisuje u `inbox/` vault-a |
| POST | `/api/admin/quit` | Gašenje (samo sa 127.0.0.1) |
| POST | `/api/cmd/{playpause,next,prev,volup,voldown,mute}` | Kontrola trenutne media sesije |
| POST | `/api/volume/{0-100}` | Jačina sistema (pycaw) |
| POST | `/api/open/{spotify,youtube,music}` | Otvara Spotify, YouTube ili M3U plejlistu iz `~/Music` |

Prima samo privatne IP adrese i samo komande sa liste. Moduli: `bento_weather`, `bento_mail`, `bento_vault`,
`bento_mem`, `bento_config`. Podešavanja su u `bridge/config.json` (pravi se sam iz `config.example.json`;
**nije u git-u** jer sadrži Gmail app-lozinku).

**Obsidian pravila:** dnevna beleška = `daily/YYYY-MM-DD.md`; zadaci = `- [ ]` / `- [x]` iz dnevne beleške i inbox-a;
„Sledeće:“ = najbliži neurađen zadatak sa vremenom (`- [ ] 14:00 sastanak`).

**RAM budžet BentoBridge-a:** cilj ≤ 30 MB, maksimum 50 MB (meri se `GetProcessMemoryInfo`, loguje u `bridge.log`
i vraća u `/api/status`). Jačina zvuka ide direktno preko Core Audio interfejsa (bez `pycaw.utils`/`psutil`).

## API 16 pravila (obavezna)
- Samo **Java 7** sintaksa, `minSdkVersion 16`, bez AndroidX / Material / ConstraintLayout / RecyclerView / Play Services / OkHttp.
- Nijedan poziv iznad API 16 — svaki build se proverava `javap` listom referenci.
- Nula alokacija u `onDraw()`, bez `clipPath` / `BlurMaskFilter` / `setElevation` / `setLetterSpacing`, bez `canvas.scale` za path-ove (HWUI 4.1 kešira teksture).
- Mreža isključivo na pozadinskoj niti (`HandlerThread`).

## Izmereno na uređaju
| Metrika | Vrednost |
|---|---|
| SoC | Amlogic Meson6, 2× Cortex-A9, Mali-400 |
| RAM sistema | 428 MB (heap limit po aplikaciji 48 MB) |
| Ekran za aplikaciju | 1024×720 @ 160 dpi (sistemska traka 48 px) |
| **Bento Hub PSS** | **~11,4 MB** (v0.5.0, Rustic Glass + rotacija + radio; CPU ~10 % dok svira radio) |
| BentoBridge (Windows) | 18,9 MB na startu, ~23 MB u radu (cilj ≤ 30, max 50) |
| Pokretanje | ~1,2 s |
| Bluetooth | **nema** (`pm list features`) → zvuk ide sa PC-a |
| Veza sa PC-om | tablet sam nađe BentoBridge za ~10 s (UDP), status svake 2 s |

## Struktura repoa
```
bento-hub-16/
├── android/                 # Android aplikacija (API 16, Java 7, bez Gradle-a)
│   ├── AndroidManifest.xml
│   ├── src/main/java/       # zajednički kod (io.github.bentohub.*)
│   ├── src/nobt/java/       # varijanta bez Bluetooth-a (CMX Aquila)
│   ├── src/bt/java/         # varijanta sa Bluetooth zvučnikom (A2DP)
│   ├── res/                 # ikonice, vrednosti
│   └── assets/              # fontovi (OFL), radio lista, zvuci budilnika
├── bridge/                  # BentoBridge — PC strana (Python)
├── scripts/windows/         # skripte za korisnike (instalacija, bridge, Wi-Fi ADB)
│   └── dev/                 # skripte za razvoj (vizuelni test, test radija/budilnika)
├── tools/                   # api16_audit.py, gen_alarm_tones.py, git-hooks/
├── docs/                    # specifikacija (SR/EN), izveštaj razvoja, plan do v1.0
├── build.sh                 # build oba APK-a
├── CHANGELOG.md · LICENSE · README.md
```

## Build i pokretanje
**APK (Linux, bez Gradle-a), dve varijante:**
```
sudo apt install aapt dalvik-exchange apksigner zipalign android-sdk-platform-23
./build.sh all        # ili: ./build.sh nobt | ./build.sh bt   → build/BentoHub16-nobt.apk, build/BentoHub16-bt.apk
```
`android/src/main/java` je zajednički kod, `android/src/nobt/java` (bez BT dozvole i koda) i `android/src/bt/java` (klasični A2DP).
`BuildConfig.HAS_BLUETOOTH` generiše skripta. `tools/api16_audit.py` posle svakog build-a pravi listu svih API referenci (javap)
i obara build na poznate API 17+ pozive. `aapt → javac (Java 7, bootclasspath android.jar) → dx → zipalign → apksigner (v1+v2, min 16)`.
Ključ `bento.jks` **nije u repou** i build ga nikad ne pravi sam (novi ključ = aplikacija ne može da se nadogradi).

**Windows — `scripts/windows/`:**
| Skripta | Šta radi |
|---|---|
| `install-app.bat` | Instalira/nadograđuje aplikaciju (`adb install -r`, podaci ostaju); `install-app.bat bt` za BT varijantu |
| `connect-tablet-wifi.bat` | ADB preko Wi-Fi-ja (port 5555); IP adresu čita sa tableta preko USB-a ili je pita |
| `install-bridge.bat` | Instalira BentoBridge u `%LOCALAPPDATA%\BentoBridge`, Python okruženje, autostart bez prozora |
| `stop-bridge.bat` | Gasi BentoBridge (autostart ostaje) |
| `autostart-on.bat` / `autostart-off.bat` | Uključuje / isključuje automatsko pokretanje BentoBridge-a |
| `run-bridge-console.bat` | BentoBridge u prozoru (za proveru i razvoj) |
| `dev/test-tablet.bat` | Vizuelni test: sve teme i ekrani, budilnik, memorija, CPU → `test-tablet/` |
| `dev/test-radio-alarm.bat` | Test domaćih radio stanica (PC + tablet) i budilnika → `test-radio-alarm/` |

## Plan
Plan do v1.0 je u [`docs/roadmap-v1.0.md`](docs/roadmap-v1.0.md); izveštaj razvoja u [`docs/development-report.sr.md`](docs/development-report.sr.md).

## Dnevnik promena

Cela istorija je u [`CHANGELOG.md`](CHANGELOG.md).

## Licenca

MIT — vidi [`LICENSE`](LICENSE). Fontovi u `android/assets/fonts` su pod SIL Open Font License 1.1 (licence su uz fontove).
