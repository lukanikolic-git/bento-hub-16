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

## Build i pokretanje
**APK (Linux, bez Gradle-a), dve varijante:**
```
sudo apt install aapt dalvik-exchange apksigner zipalign android-sdk-platform-23
./build.sh all        # ili: ./build.sh nobt | ./build.sh bt
```
`src/` zajednički kod, `src-nobt/` (bez BT dozvole i koda) i `src-bt/` (klasični A2DP, API 11+). `BuildConfig.HAS_BLUETOOTH`
generiše skripta. `tools/api16_audit.py` posle svakog build-a pravi listu svih API referenci (javap) i obara build na poznate API 17+ pozive.
`aapt → javac (Java 7, bootclasspath android.jar) → dx → zipalign → apksigner (v1+v2, min 16)`.
Ključ `bento.jks` **nije u repou** — bez istog ključa `adb install -r` ne može da ažurira aplikaciju.

**Windows:**
| Fajl | Šta radi |
|---|---|
| `win/PCBridge.bat` | Pravi `bridge/.venv` (Python 3.12), instalira pakete, pokreće BentoBridge |
| `win/Test.bat` | Instalira APK preko ADB-a, slika sve ekrane, snima logcat + meminfo u `out/` |
| `win/Faza1.bat` | Pun test: dijagnostika PC-a i tableta + test povratka u HUB posle 90 s |
| `win/BentoBridge_Autostart_UKLJUCI.bat` | Prečica u Startup (pythonw, bez prozora) + odmah pokreće bridge |
| `win/BentoBridge_Autostart_ISKLJUCI.bat` | Briše prečicu i gasi bridge |
| `win/BentoBridge_Zaustavi.bat` | Gasi bridge koji radi u pozadini |

## Plan
- [x] Faza 1 — UI, sistemske funkcije, PC audio daljinski — **proverena na uređaju** ([izveštaj](docs/IZVESTAJ.md))
- [x] Faze 2–4 (v0.4.0) — vreme, autostart, Obsidian, Gmail, TAB audio, noćni režim, swipe kartice, FOKUS — **test prošao na uređaju**
- [ ] v0.5.0 — domaći radio, rotacija, Rustic Glass izgled *(test na uređaju: `win/Faza5_Test.bat`)*
- [ ] v0.5.3 — budilnik, dnevna beleška, kalendar, rokovi, FOKUS statistika *(test na uređaju)*
- [ ] Faza 6 (v0.6.0) — Liquid Glass tema *(test na uređaju: `win/Faza6_Test.bat`)*
- [ ] Kasnije: Gmail app-lozinka i kalendar link (korisnik), debloat (samo uz potvrdu)

## Dnevnik promena
- **docs** — Tehnička specifikacija po arc42 šablonu (ISO/IEC/IEEE 42010): [srpski](docs/BentoHub16_Tehnicka_Specifikacija_SR.md) · [English](docs/BentoHub16_Technical_Specification_EN.md).
- **0.9.1** — Odluke korisnik: **MIT licenca** (`LICENSE`), noćni režim podrazumevano **automatski** (uređaj sa senzorom svetla → „Auto: svetlo" + **svetlina ekrana po senzoru** u 4 stepena: < 5 lx 15 %, < 40 lx 35 %, < 250 lx 60 %, inače sistemska; bez senzora, kao CMX → „Auto: zalazak"; jednom primenjeno i na postojeću instalaciju), pregled dana se sam zatvara posle 60 s (nikad dok budilnik zvoni). Izdanje v1.0 sadrži oba APK-a (nobt + bt).
- **0.9.0** — Početak pripreme za v1.0 (`docs/PLAN_v1.0.md`). Runda 3: log dodira „Ugasi/Odloži", uspravno niži grafikon i naslov doka u 2 reda bez oznake izvora, čuvar ekrana 24/24, traka napretka samo kad svira. UI dizajn pregled: skrol traka u Podešavanjima više ne prekriva vrednosti, uspravni HUB (prognoza ≥ pola visine), Gmail red se ne prikazuje dok Gmail nije povezan, bez uputstava i žargona u tekstu (README, config.json, „prevuci prsten", „tapni…"), mirna gornja traka (Wi-Fi samo ikonica, boja samo kad PC nije dostupan ili je baterija ≤ 15 %), temperatura 72 (sat vodi), izabrano trajanje FOKUS-a punom akcent bojom, plejer bez „pritisni ▶" (ime stanice).
- **0.8.2** — **UI runda 2 (dva nezavisna testera, 35 nalaza):** jedna mreža kolona 7/5 (Zadaci 50/50, AUDIO ogledalo 5/7), skala naslova 28 / 20 / 15–16, obe kolone Podešavanja se skroluju (vidljiva traka + izbledela ivica), „Pun ekran" zatamnjen bez root-a, prazna stanja (Zadaci centrirano, Audio bez putanje, Beleške „Povezano sa Obsidian-om"), FOKUS „Slobodan fokus" + Reset samo kad treba, HUB kartica „Danas", ikonice/izvor u boji teme („Tablet" umesto „TAB"), dugmad ≥ 44 px, Tokyo fokus okvir i na Zadacima, ekran budilnika 100 % neproziran bez gornje trake i doka. **Optimizacija:** stari UI više ne ostaje u memoriji posle promene teme (fokus/IME reference na 4.1 + animatori + aurora petlja; `releaseUi`/`releaseFocus`), uklonjen sav mrtav kod drveta (Palette wood/glass polja, KH/KG/KV, `rusticCard`, ne-liquid grane), TopBar/AudioBar ne prave pozadine i ne menjaju tekst svake 2 s ako se ništa nije promenilo, BackgroundView ne pravi shadere svaki minut, RingView računa podeoke u onSizeChanged, TightText kešira širinu. Test: `heap` intent radi GC pre merenja.
- **0.8.1** — **Budilnik se čuje:** ton i FOKUS pištanje idu na STREAM_MUSIC (jačina alarma na CMX tabletu je praktično nečujna), start 25 % → 100 % za 90 s, test odmah puna jačina aplikacije, „Probaj" upozori kad je jačina 0. **Ekran budilnika:** ceo neprozirni ekran — „Budilnik", veliko vreme, „Ugasi" 96 px, „Odloži 9 min" odvojeno; posle „Ugasi" isti prozor pokazuje pregled dana. **UI runda (nezavisni tester, 20 nalaza):** Podešavanja — leva kolona se skroluje, redovi prirodne visine (+12 px gore/dole), fiksno zaglavlje; Tokyo traka bez ikonica (zupčanik se vidi), uspravno brojevi radnih prostora; prognoza — savet u svom redu (2 reda), „Osećaj" bez vetra; HUB uspravno — sat iznad prognoze preko cele širine; najmanji tekst 13, sporedni ton ≥ 4,8:1 u svim temama; bez stalnih uputstava za gest („24 h"); prazna stanja (Gmail nije povezan, „32 radio stanica · pritisni ▶"); dok sakriven na AUDIO ekranu; „SPAVANJE" + dugmad 44 px; aurora 8 fps.
- **0.8.0** — **Tokyo Night** (četvrta tema, i3/Wayland stil): prozori oštrih uglova sa razmakom 8 (i3-gaps), glavna zona ima fokus okvir 2 px u plavoj `#7AA2F7`, gornja traka kao i3bar/waybar (`1:hub 2:zadaci …`, aktivni radni prostor puna plava), **Hyprland prelaz** (radni prostor klizne 48 px + pojavi se, 220 ms) i **živa pozadina** (3 meke mrlje plava/ljubičasta/cijan, ~10 fps, gotove 128×128 slike; staje u pozadini i u čuvaru ekrana). **Budilnik sa pravim zvucima**: 4 ugrađena tona bez interneta (Marimba, Digitalni bip, Klasično zvono, Svitanje; `tools/gen_alarm_tones.py`, `assets/alarm/*.pcm`, `AlarmTone` na STREAM_ALARM, pojačavanje 8 → 100 % za 2 min), Radio i Kiša i dalje; ako radio ne proradi → ton. Podešavanja: Zvuk · Stanica · Dani · ▶ Probaj. Dok zvoni: **Odloži 9 min** i **Ugasi budilnik** (ranije „U redu" nije gasilo zvuk). Novi ključ `alarm_station`; `alarm_src ≤ -10` = ton. Test: `preview_mode tokyo`, `alarm_src`, `alarm_stop`, `tone_preview`.
- **0.7.1** — Pozadina bez tačkica: fluid i mraz su sada ARGB_8888 bez Bayer dithera (565 + šara se pri uvećanju 4× videla kao tačke), prozor RGBA_8888, orbovi sa mekšim opadanjem (1 − d²/r²)³; Bento/Mocha blaži orbovi. **Razmaci po jednoj skali** (4-pt mreža 4/8/12/16/20/24/32): margina ekrana = razmak kartica = 16, unutrašnji razmak svih kartica 20 (`Ui.padScreen/padCard/gutter`), ikonica → tekst 8/12, visine redova na mreži od 8. **Drvo uklonjeno**: tema „Rustic" je sada **Mocha** (tamna kafa/kakao, krem tekst, bakarni akcenat, Bento nivoi); vrednost u prefs ostaje `rustic`. Teme: Bento Glass → Liquid Glass → Mocha. `preview_mode mocha`.
- **0.7.0** — Bento Glass: teme **Alabaster** (svetlo) i **Graphite** (tamno), Auto ih menja po danu/noći (noću u vreme spavanja Night Amber). Nivoi: `Ui.hero` (staklo), `Ui.flat` (ravno), `Ui.hairline` (linija). TopBar bez pilula: tekst + podvlaka 2 px, status kao običan tekst; donja traka kao tanak dok (60 umesto 72), plej bez diska, tanak klizač. HUB: sat bez kutije, vreme jedino staklo, „Sledeće" i „+ Brza beleška" kao tekst, mejl/zadaci sa linijama umesto kutija. AUDIO: plejer je heroj, leva kolona uža. Podešavanja: kategorije (Izgled i ekran / Zvuk i budilnik / Sistem), dijagnostika kao specifikacija sa linijama, manji prekidači sa belom ručicom. FOKUS: prsten bez kutije. Liquid, Rustic, Night Amber i svi fontovi ostaju. `preview_mode alabaster|graphite`.
- **0.6.4** — Test v0.6.3: 0 grešaka, 16 MB PSS, 1 % CPU; tabovi sa ikonicama i bojama rade u obe orijentacije. **Tablet nema root** (`su` ne postoji), pa Android traka ostaje (zatamnjena); prekidač „Pun ekran" to i piše. Ispravke: klizači najviše 24 jedinice debljine; u svetlom izgledu plava ispuna na sivoj traci (kao iOS), u tamnom bela (Control Center).
- **0.6.3** — **Pun ekran:** Podešavanja → „Pun ekran (sakrij Android traku)". Android 4.1 tablet traka ne može da se sakrije iz aplikacije (immersive postoji tek od 4.4), pa se uz **root** zaustavlja SystemUI (vraća se istim prekidačem ili restartom; posle restarta aplikacija je sama ponovo sakrije). Bez root-a prekidač se vraća i objašnjava zašto. **Manje interneta na PC-u:** vreme na 20 min (bez TLS-a), mejl na 10 min, kalendar na 30 min uz gzip i uslovni GET (304 = 0 KB); `bridge.log` beleži „internet danas X KB".
- **0.6.2** — Tabovi kao na iPadOS-u: ikonica + naziv (Hub, Zadaci, Beleške, Audio, Fokus), svaki u svojoj Apple boji (plava, narandžasta, žuta, roze, indigo); „kap" dobija ton boje aktivnog taba (svetlo: bela sa daškom boje, tamno: obojeno staklo); uspravno neaktivni tabovi samo ikonica. **Čuvar ekrana** ima svoj red u Podešavanjima (Noću / Uvek / Isključen + „Pokaži"); „Noću" ide po zalasku sunca jer tablet nema senzor svetla; noću je uvek ćilibar. Test v0.6.1: 0 rušenja, 14,2 MB PSS.
- **0.6.1** — Apple izgled: sistemske boje iOS/macOS 26 (label, secondary, #007AFF / #0A84FF, zelena, crvena), bistrije staklo i beli dvostruki rub, neutralno sivo tamno staklo, Tahoe pozadine (svetlo nebo-plava sa lavandom; tamno teget-ljubičasta). **Fontovi** (Podešavanja → Font): **Inter** (podrazumevano, najbliži Apple SF Pro; Inter Display za sat i velike brojeve), Manrope, **JetBrains Mono NFM**; svi smanjeni na srpsku latinicu, cifre iste širine, OFL licence u `assets/fonts`. **Čuvar ekrana** u stilu teme (Liquid fluid + staklena kapsula, Rustic drvo, ćilibar noću) i izbor Noću / Uvek / Isključen. Ikonice tanje (SF Symbols „regular"). `preview_font` za snimke. Test v0.6.0: 0 rušenja, 13,6 MB PSS, 3 % CPU.
- **0.6.0** — Liquid Glass (Light + Dark + Night Amber, Rustic ostaje): `GlassBackdrop` (sharp 256×192 + frost 64×64 ≈ 104 KB, bez ručnog `recycle()`), `LiquidGlassDrawable` (senka, frost `BitmapShader` sa lupom 1,08×, telo + meniskus u jednom gradijentu, rub 1 px na centrima piksela, kosina; prekidač `USE_SHADER_FROST`), „kap" tab sa odvojenim ivicama (240 ms), kapsule-trake u istoj visini kao v0.5, Control Center klizači, `TightText` sat u SemiBold-u, Tema/Izgled u Podešavanjima, `preview_mode` za snimke (bez upisa), novi ključevi `theme`/`appearance`/`night_amber_clock`, uklonjen `PlaceholderScreen`, `Faza6_Test.bat`. Rollback: lokalna oznaka `pre-v0.6.0-v0.5.1` (= v0.5.4).
- **0.5.4** — Test v0.5.3 na uređaju: budilnik, dnevna beleška, rokovi, FOKUS statistika i vault rade; tablet 12,8 MB PSS, bridge 23,4 MB (cilj ≤ 30). Ispravke: plejer na posebnoj niti (Amlogic `AmSuperPlayer` ume da blokira 20+ s pa UI nikad ne čeka), trouglovi u donjoj traci uspravno (softverski sloj), FOKUS kartica uspravno staje cela; test daje 17 s po stanici.
- **bezbednost** — Prvi commit je greškom imao email `<wrong-email>`, pa je GitHub prikazivao tuđi nalog među Contributors (bez ikakvog pristupa). Istorija je ispravljena (svi commit-i na `lukanikolic-git`), a hook-ovi u `tools/git-hooks` od sada blokiraju commit/push sa bilo kojim drugim emailom.
- **0.5.3** — Nove funkcije: **radio budilnik** (fade-in 2 min, rezerva kiša, posle restarta se ponovo zakazuje), **dnevna beleška jednim dodirom** (šablon iz vault-a), **Google Kalendar** u „Sledeće:" (privatni ICS link, `calendar_ics` u config.json), **rokovi** iz celog vault-a (ZADACI), **FOKUS statistika** za 7 dana. Ispravke: trouglovi na dugmadima uspravno (HWUI 4.1 keš putanja), zupčanik uspravno. RAM bridge-a: novi cilj ≤ 30 MB (max 50).
- **bridge** — Obsidian vault: ako putanja iz `config.json` ne postoji, bridge sam nađe folder sa `.obsidian` (D:\Notes, Documents, home) i pokušava ponovo svakog minuta (disk koji kasni pri autostartu); u log upisuje tačan razlog.
- **0.5.2** — Gornja traka: umesto temperature baterije (ličila je na prognozu) prikazuje **nivo baterije** sa ikonicom koja se puni (akcent boja dok se puni, upozorenje ≤ 15 %); temperatura se pojavljuje samo kao upozorenje kad je tablet ≥ 40 °C. Vidi se i uspravno.
- **0.5.1** — Test v0.5.0 na uređaju: rotacija radi (uspravno i horizontalno), PSS 11,4 MB. Ispravke: uspravno se meri stvarni prostor aplikacije (donja traka više nije ispod sistemske), bez temperature u gornjoj traci uspravno, „dimljenije" staklo radi čitljivosti, uklonjene Radio S stanice (ne rade ni sa PC-a ni sa tableta) → 32 stanice; bridge vreme preko običnog HTTP-a bez `ssl` modula (~5 MB RAM-a manje).
- **0.5.0** — Rustic Glass izgled (drvo 256×384 RGB_565 ≈ 196 KB, generisano jednom; staklene kartice gradijentom, kapsule), rotacija po senzoru (`screenOrientation="user"`, `Ui.flip()` pretvara dvokolonske ekrane u kolonu, UI se gradi ponovo bez restarta aktivnosti), 35 radio stanica sa rezervnim URL-ovima, timeout pripreme 15 s, mrtve stanice prigušene i preskočene, `Faza5_Test.bat` (radio na tabletu + uspravni snimci).
- **0.4.0** — Faze 2–4: dual flavor nobt/bt, direktno vreme, 24 h graf, auto noć, TAB audio, Mini PC Deck, swipe zadaci/Gmail, FOKUS log, jutarnji brifing.
- **0.3.0** — Faza 2: live vreme za Beograd (preko PC-a), Obsidian dnevna beleška + brze beleške u `inbox/`, zadaci i „Sledeće:“ iz vault-a, Gmail (IMAP), BELEŠKE tab, nove ikonice za vreme (kiša, sneg, magla, oluja, mesec), autostart BentoBridge-a, merenje RAM-a bridge-a, jedna instanca.
- **0.2.1** — Potvrđeno na uređaju: tablet nalazi PC i prikazuje „Sada svira“ (Chrome/YouTube). Naslov pesme u 2 reda, brže ponovno povezivanje (5 s). Dodat `docs/IZVESTAJ.md`.
- **0.2.0** — Tablet nema Bluetooth → AUDIO tab i donja traka postaju daljinski za PC; dodat BentoBridge (Python).
- **0.1.2** — Centriran FOKUS prsten; prazna temperatura prikazuje „—“.
- **0.1.1** — Prikaz preko lock screen-a; brzi `Test.bat`.
- **0.1.0** — Faza 1: Bento UI, FOKUS, Podešavanja, sistemske funkcije.

## Licenca

MIT — vidi [`LICENSE`](LICENSE). Fontovi u `assets/fonts` su pod SIL Open Font License 1.1 (licence su uz fontove).
