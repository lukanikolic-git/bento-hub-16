# Bento Hub 16 — izveštaj (Faza 1)

*Stanje: 20. decembar 2026, v0.2.1 · repo: https://github.com/lukanikolic-git/bento-hub-16*

## 1. Rezime
Faza 1 je **završena i proverena na tabletu**. Aplikacija radi na CMX Aquila 080-0508 (Android 4.1.1, API 16),
troši **~9,8 MB RAM-a (PSS)** i **~7 MB Java heap-a**, bez ijedne greške u logcat-u.
Pošto tablet nema Bluetooth, AUDIO je preuređen u **daljinski za PC muziku** (Spotify / YouTube / lokalna muzika)
preko novog Windows servisa **BentoBridge**. Proveren je uživo: tablet je sam našao PC i prikazao pesmu koja svira u Chrome-u.

## 2. Šta je urađeno

### 2.1 Dijagnostika
| Stavka | Nalaz |
|---|---|
| Tablet | Amlogic Meson6, 2× Cortex-A9, Mali-400, 428 MB RAM, heap limit 48 MB |
| Ekran | 1024×768, 160 dpi; aplikaciji ostaje 1024×720 (sistemska traka 48 px) |
| Senzori | akcelerometar, kompas, **senzor svetla** |
| Bluetooth | **ne postoji** (nema u `pm list features`, `BluetoothAdapter` = null) |
| Ostalo | Facebook i Twitter rade u pozadini i troše RAM |
| PC (Windows) | ADB ✔, Java 21 ✔ (bez `javac` na PATH-u), SDK platforme 36/36.1 (nema API 16), Gradle 8.13/9.3.1, Python 3.12 + 3.14, **nema ffmpeg-a** |

### 2.2 Aplikacija (Android, API 16)
- **Build bez Gradle-a**: aapt → javac (Java 7, `android.jar`) → dx → zipalign → apksigner (v1+v2). APK ~181 KB.
- Svaki build se proverava `javap` listom: **nijedan poziv iznad API 16**.
- **UI (Modern Bento)**: tamna atmosferična pozadina po dobu dana (preračun jednom u minutu), zaobljene kartice sa tankim okvirom,
  font Manrope (srpska latinica, tabelarne cifre), **28 ikonica crtanih kodom**, ništa od Holo stila.
- **Ekrani**: HUB 2×2 (sat 140 px, vreme Beograd, dnevna beleška, mejlovi & zadaci + FOKUS), AUDIO (daljinski), FOKUS (prsten + 15/25/50 min),
  BELEŠKE (stilizovano prazno stanje), Podešavanja (prekidači + info o uređaju).
- **Gornja traka**: tabovi + bedževi Wi-Fi / BT / temperatura baterije / PC Online-Offline + noćni režim + zupčanik.
- **Donja traka**: uvek prisutan daljinski (play/pauza, napred/nazad, mute, jačina prevlačenjem).
- **Sistem**: ekran uvek uključen, prikaz preko lock screen-a, pixel-shift 1–2 px / 3 min, upozorenje za bateriju > 40 °C,
  auto-povratak u HUB posle 90 s (osim tokom FOKUS-a), noćni režim (topli ton + 20 % osvetljenosti), opcioni kiosk (HOME).

### 2.3 BentoBridge (Windows, Python 3.12)
- Pronalaženje bez kucanja IP-a (UDP broadcast) + rezervni put preko USB-a (`adb broadcast`).
- HTTP API samo za kućnu mrežu: status, play/pauza/napred/nazad, jačina, mute, otvaranje Spotify / YouTube / plejlista iz `Music`.
- Windows media sesija (SMTC) → radi sa Spotify-jem, YouTube-om u pregledaču, Media Player-om…; jačina preko pycaw;
  rezerva: medijski tasteri.
- Pokretanje: `PCBridge.bat` (sam pravi `.venv` i instalira pakete).

### 2.4 Test na uređaju
| Test | Rezultat |
|---|---|
| Instalacija preko ADB-a | ✔ |
| Svih 5 ekrana, dan i noć | ✔ screenshotovi čisti |
| Auto-povratak u HUB posle 90 s | ✔ (log: tačno 90 s) |
| FOKUS tajmer, noćni režim, promena ekrana | ✔ |
| Pronalaženje PC-a | ✔ ~10 s posle starta |
| „Sada svira“ sa PC-a (Chrome / YouTube) | ✔ naslov, izvor, jačina 100 % |
| Dodir na play/pauza/jačinu sa tableta | ⏳ nije automatski testirano — probaj rukom |
| RAM | ✔ 9,8 MB PSS, 7 MB heap (cilj < 25–30 MB) |
| Greške / crash | ✔ nula |

### 2.5 Infrastruktura
- GitHub repo `lukanikolic-git/bento-hub-16` (javni), developer GitHub App samo za taj repo.
- Posle svakog zadatka: commit + push + ažuriran README (pravila u `developer.md`).
- Windows skripte: `Faza1.bat` (pun test), `Test.bat` (brzi test, ~1 min), `PCBridge.bat`.
- Ključ za potpisivanje (`bento-signing.jks`) samo lokalno u `Downloads\BentoHub16` — **čuvaj ga**.

## 3. Šta predlažem dalje (čeka tvoju potvrdu)

| # | Predlog | Zašto | Procena |
|---|---|---|---|
| 1 | **Live vreme za Beograd** (Open-Meteo) preko BentoBridge-a | Android 4.1 nema TLS 1.2 uključen po defaultu → HTTPS ide preko PC-a; tablet dobija gotov JSON. Fallback: direktno kad PC nije uključen. | ~30 min |
| 2 | **BentoBridge se sam pali sa Windowsom** (Startup, bez prozora) + ikonica u tray-u | Da ne moraš da kliktaš `PCBridge.bat` svaki put | ~20 min |
| 3 | **Obsidian dnevna beleška + brza beleška** preko bridge-a (čitanje današnje beleške, upis brze beleške u vault) | Kartica „Dnevna beleška“ i tab BELEŠKE postaju pravi | ~45 min |
| 4 | **„Sledeće:“, mejlovi i zadaci** na HUB-u (kalendar / inbox / zadaci preko PC-a) | Popunjava preostale placeholdere na HUB-u | ~45 min, zavisi od izvora (Google, Outlook, Obsidian) |
| 5 | **Auto noćni režim po senzoru svetla** + **ADB preko Wi-Fi-ja** + debloat (Facebook/Twitter) | Manje ručnog rada, više slobodnog RAM-a, tablet bez USB kabla | ~30 min |

Preporuka za Fazu 2: **1 + 2**, pa 3. Beogradta od ovoga ne počinjem bez tvog „može“.
