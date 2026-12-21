# Bento Hub 16: Tehnička specifikacija i opis arhitekture

| Polje | Vrednost |
|---|---|
| Oznaka dokumenta | BH16-TS-001-SR |
| Verzija dokumenta | 1.9 |
| Verzija softvera | 0.9.2 (versionCode 25) |
| Datum | 21. decembar 2026. |
| Status | Važeći; v0.5.1 čeka potvrdu na uređaju |
| korisnik | lukanikolic-git |
| Autor | developer (developer): ceo kod, build, testovi i dokumentacija |
| Šablon | arc42 (opis arhitekture softvera), usklađen sa ISO/IEC/IEEE 42010 |
| Repozitorijum | `github.com/lukanikolic-git/bento-hub-16` |
| Engleska verzija | `specification/technical-specification.en.md` |

---

## 1. Uvod i ciljevi

### 1.1 Svrha sistema
Bento Hub 16 pretvara stari Android tablet (CMX Aquila, Android 4.1.1) u zidni ili stoni kontrolni panel.
Prikazuje sat, vreme za Beograd, zadatke i beleške iz Obsidian-a, Gmail i FOKUS tajmer, a služi i kao daljinski
upravljač za muziku na PC-u. Pomoćni program BentoBridge na Windows PC-u daje podatke i izvršava komande.

### 1.2 Funkcionalni zahtevi (sažetak)

| ID | Zahtev |
|---|---|
| FR-01 | HUB ekran: sat, datum, „Sledeće:", vreme sa 24 h grafikom i savetom, beleška, mejl/zadaci, FOKUS |
| FR-02 | Kontrola zvuka na PC-u: šta svira (SMTC), plej/pauza/dalje, pomeranje, jačina, YouTube pretraga, PC muzika |
| FR-03 | Zvuk na tabletu: lokalna muzika, HTTP radio (32 stanice, domaće prve), ambijent (kiša, braon šum, vetar), sleep tajmer |
| FR-04 | Obsidian: dnevna beleška, brze beleške, zadaci (štikliranje prevlačenjem), fokus log, „Sledeće:" |
| FR-05 | Gmail: poslednjih 10–15 nepročitanih, prevlačenje za sakrivanje (bez označavanja kao pročitano po difoltu) |
| FR-06 | FOKUS tajmer sa povlačenjem po prstenu (5–90 min) vezan za „SADA" zadatak |
| FR-07 | Auto noćni režim (senzor svetla ili zalazak sunca) i topli noćni sat |
| FR-08 | Rotacija: horizontalno i uspravno, bez restarta aplikacije |
| FR-09 | Rad bez PC-a: keš, direktno vreme posle 30 min, Outbox za izmene |
| FR-10 | Jutarnji brifing 06–11 h |
| FR-11 | Radio budilnik sa postepenim pojačavanjem i rezervom (kiša) |
| FR-12 | Dnevna beleška jednim dodirom iz šablona vault-a |
| FR-13 | Google Kalendar (privatni ICS) u „Sledeće:" |
| FR-14 | Rokovi iz celog vault-a i FOKUS statistika za 7 dana |

### 1.3 Ciljevi kvaliteta (prioritet)

| # | Cilj | Mera |
|---|---|---|
| Q1 | **Mala potrošnja resursa** | Tablet ≤ 25 MB Java heap (izmereno ~7 MB, ~11,4 MB PSS); bridge ≤ 30 MB (max 50) |
| Q2 | **Glatkoća na slabom hardveru** | Nula alokacija u `onDraw`, bez blur-a i `clipPath`-a, plitka hijerarhija |
| Q3 | **Pouzdanost bez PC-a** | Svi ekrani rade iz keša; izmene se ne gube (Outbox) |
| Q4 | **Kompatibilnost sa API 16** | 0 poziva iznad API 16 (automatski audit pri svakom build-u) |
| Q5 | **Jednostavno održavanje bez programera** | Instalacija i test jednim dvoklikom; dokumentacija se ažurira pri svakom push-u |

### 1.4 Učesnici

| Uloga | Ko | Očekivanja |
|---|---|---|
| korisnik / korisnik | korisnik | Odobrava faze, pokreće testove, koristi tablet |
| Razvojni tim | developer (developer) | Kod, build, testovi, dokumentacija, push |
| Budući održavalac | developer u novoj sesiji | Pravila u `developer.md`, ovaj dokument, README |

---

## 2. Ograničenja

### 2.1 Tehnička ograničenja

| ID | Ograničenje | Posledica |
|---|---|---|
| C-01 | Android 4.1.1 (API 16) | Nema AndroidX, Jetpack, Material, ConstraintLayout, RecyclerView, ViewPager2, Play Services, OkHttp/Retrofit, VectorDrawable, RippleDrawable, `setElevation`, `java.time`, lambdi i Stream-a |
| C-02 | 428 MB RAM, heap limit 48 MB | Bez biblioteka i velikih slika; `largeHeap=false` |
| C-03 | 2× Cortex-A9, Mali-400 | Bez blur-a, `clipPath`-a i `BlurMaskFilter`-a; HWUI 4.1 ima greške sa `canvas.scale` |
| C-04 | Nema Bluetooth-a | Zvuk ide preko PC-a; BT podrška samo u posebnoj `bt` varijanti |
| C-05 | Stari TLS na 4.1 | HTTP gde je moguće; TLS 1.2 rezerva samo za vreme |
| C-06 | Bez `SYSTEM_UI_FLAG_IMMERSIVE` | `Theme.NoTitleBar.Fullscreen` + `FLAG_FULLSCREEN` + `SYSTEM_UI_FLAG_LOW_PROFILE`; tablet traka se sakriva samo uz root (`SystemBar`) |
| C-07 | Nema senzora svetla | Noćni režim „Auto: zalazak" ili ručno; čuvar ekrana po zalasku sunca |
| C-08 | Internet saobraćaj PC-a mora biti mali | Retki intervali, gzip, uslovni GET, brojač bajtova |

### 2.2 Organizaciona ograničenja
- korisnik ne piše kod; sve mora da se pokreće dvoklikom na Windows-u.
- Svaka faza traži izričitu potvrdu („DA").
- Posle svakog zadatka: commit, push i ažuran README.
- `.bat` fajlovi: CRLF, bez `|` pipe-a, prozor ostaje otvoren.
- Ključ za potpisivanje (`*.jks`) i `config.json` (Gmail lozinka) nikad ne idu u git.

---

## 3. Kontekst i obuhvat

### 3.1 Poslovni kontekst

```
                 ┌──────────────┐
     korisnik ──────▶│  Bento Hub   │  (tablet: dodir, pogled sa udaljenosti)
                 │  (tablet)    │
                 └──────┬───────┘
                        │ LAN (Wi-Fi)
                 ┌──────▼───────┐        ┌───────────────┐
                 │  BentoBridge │───────▶│ Open-Meteo    │ (vreme)
                 │  (Windows PC)│───────▶│ Gmail IMAP    │ (mejl)
                 └──────┬───────┘        └───────────────┘
                        │ lokalni fajlovi / Windows API
          ┌─────────────┼───────────────┐
   Obsidian vault   Spotify/YouTube   Muzika na PC-u
   (Markdown)       (SMTC, Core Audio) (MCI)

Tablet direktno: Open-Meteo (rezerva), HTTP radio stanice.
```

### 3.2 Tehnički kontekst (interfejsi)

| Interfejs | Protokol | Port | Smer |
|---|---|---|---|
| Pronalaženje PC-a | UDP broadcast | 47016 | Tablet → LAN → Bridge odgovara |
| API bridge-a | HTTP/1.1 + JSON | 47017 | Tablet → Bridge |
| Vreme | HTTP (rezerva HTTPS) | 80/443 | Bridge → Open-Meteo; tablet direktno posle 30 min |
| Gmail | IMAPS | 993 | Bridge → Gmail |
| Kalendar | HTTPS (ICS) | 443 | Bridge → Google Kalendar |
| Radio | HTTP (Icecast/Shoutcast) | razni | Tablet → stanice |
| Konfiguracija | Android broadcast `SET_BRIDGE` | — | ADB → tablet |
| Test/instalacija | ADB (USB ili TCP 5555) | 5555 | PC → tablet |

---

## 4. Strategija rešenja

| Odluka | Rešenje | Cilj kvaliteta |
|---|---|---|
| Platforma | Čist Android SDK, Java 7, bez biblioteka | Q1, Q4 |
| UI | Gradi se u kodu; skaliranje dizajn jedinicama; sopstveni Canvas prikazi | Q1, Q2 |
| Izgled | „Rustic Glass": drvo generisano kodom jednom + staklo od gradijenata, bez blur-a | Q1, Q2 |
| Podela odgovornosti | PC radi teške stvari (SMTC, Obsidian, Gmail), tablet je tanak klijent | Q1, Q3 |
| Otpornost | Keš svega; Outbox sa UUID-om; direktno vreme kao rezerva | Q3 |
| Build | Ručni lanac alata bez Gradle-a + `javap` audit | Q4 |
| Održavanje | Test skripte jednim dvoklikom; `developer.md` pravila za  | Q5 |

---

## 5. Pogled na gradivne blokove

### 5.1 Nivo 1: sistem

| Blok | Tehnologija | Veličina |
|---|---|---|
| Aplikacija za tablet (`io.github.bentohub`) | Java 7, Android SDK API 16 | 43 fajla, ~7 300 linija; APK ~234 KB |
| BentoBridge | Python 3.12 (venv) | 7 modula, ~1 300 linija |
| Alati za test i instalaciju | Windows Batch + ADB + curl | 11 skripti, ~1 000 linija |
| Build | Bash + Python (`api16_audit.py`) | ~110 linija |

### 5.2 Nivo 2: aplikacija za tablet

| Paket | Sadržaj | Odgovornost |
|---|---|---|
| `ui` | MainActivity, HubScreen, TasksScreen, NotesScreen, AudioScreen, FocusScreen, SettingsScreen, TopBar, AudioBar, NightClockView, BriefingView, Ui, Palette, TimeFmt | Jedna aktivnost sa 6 ekrana, trake, paleta, skaliranje |
| `views` | BackgroundView, IconView (33 ikonice), WeatherChartView, RingView, SwipeRow, LevelBar, ToggleView, TightText | Sopstveno crtanje na Canvas-u |
| `weather` | WeatherStore, Forecast, WeatherAdvice, WeatherInfo | Prognoza, keš, saveti na srpskom, direktan poziv |
| `audio` | TabAudio, AmbientSynth, AudioController, AudioDeviceHook | Plejer, radio sa rezervnim URL-om, sintisajzer |
| `sync` | PcBridge, BridgeConfigReceiver | Pronalaženje, HTTP klijent, Outbox, keševi |
| `sys` | NightController, PixelShifter, IdleWatcher, BatteryMonitor, ConnectivityMonitor, AlarmClock, AlarmReceiver | Senzori, sistemski događaji, budilnik |
| `data` | Prefs, FocusTimer, DailyNote | Podešavanja i stanje |
| `android/src/nobt/java` / `android/src/bt/java` | AudioDeviceHooks | Bez BT-a (no-op) / klasični A2DP |

### 5.3 Nivo 2: BentoBridge

| Modul | Odgovornost |
|---|---|
| `bento_bridge.py` | HTTP server i ruter, UDP odgovor, bezbednosni filter, jedna instanca, merenje RAM-a |
| `media_pc.py` | SMTC (pywinrt), Core Audio (comtypes + pycaw interfejsi), MCI plejer, PC Deck, CPU/RAM (ctypes) |
| `bento_weather.py` | Open-Meteo preko sirovog HTTP socket-a, HTTPS kao rezerva |
| `bento_vault.py` | Obsidian: čitanje, atomski upis, idempotentne operacije (`applied_ops.json`); `Plan`: rokovi (keš po mtime-u), FOKUS nedelja, dnevna iz šablona |
| `bento_mail.py` | Gmail IMAP (UID, `BODY.PEEK`) |
| `bento_calendar.py` | ICS red po red, ponavljanja (RRULE/EXDATE), sledeći događaj, bez tzdata |
| `bento_config.py` | Podrazumevana podešavanja, dopuna `config.json` |
| `bento_mem.py` | `GetProcessMemoryInfo` za log RAM-a |

### 5.4 API bridge-a (izbor)
`/api/status`, `/api/hub`, `/api/weather`, `/api/media/*` (plej, pauza, dalje, seek, volume), `/api/yt/play`,
`/api/pc/*` (muzika, deck), `/api/music/list`, `/api/music/file`, `/api/tasks`, `/api/tasks/toggle`,
`/api/note`, `/api/quick`, `/api/focus/log`, `/api/mail`, `/api/mail/seen`, `/api/admin/quit` (samo 127.0.0.1).
Kompletna tabela je u README-u.

---

## 6. Pogled na izvršavanje (ključni scenariji)

### 6.1 Pronalaženje PC-a i status
1. Tablet šalje UDP broadcast na 47016; bridge odgovara imenom i IP adresom.
2. `PcBridge` na `HandlerThread`-u svake 2 s radi `GET /api/status` i pravi nepromenljiv `Status`.
3. UI nit dobija rezultat preko `Handler`-a i osvežava samo promenjene prikaze.
4. Posle 3 neuspeha: stanje „PC offline", ponovni pokušaj na 5 s.

### 6.2 Štikliranje zadatka (Outbox)
1. Korisnik prevuče zadatak udesno → animacija i „Poništi" od 5 s.
2. Posle 5 s operacija `{uuid, op: toggle, ...}` ide u Outbox (`SharedPreferences`).
3. Kad je PC dostupan, `flushQueue` šalje operacije redom; bridge proverava `applied_ops.json` i primenjuje samo nove.
4. Upis u vault je atomski (privremeni fajl + `os.replace`).

### 6.3 Vreme kad PC nije dostupan
1. Tablet uvek prikazuje keš sa oznakom „pre X min".
2. Ako bridge nije dostupan > 30 min, `WeatherStore.fetchDirect` zove Open-Meteo preko HTTP-a, a ako to ne uspe, HTTPS sa TLS 1.2 socket fabrikom.
3. Rezultat se normalizuje u isti oblik kao sa bridge-a.

### 6.4 Rotacija
1. Sistem javi promenu orijentacije; aktivnost se **ne** restartuje (`configChanges`).
2. `onConfigurationChanged` → `Ui.init` → `buildUi()`; koren meri stvarni prostor i po potrebi ponovo gradi UI (`Ui.setSize`).
3. `Ui.flip` dvokolonske redove pretvara u kolone; podaci se upisuju iz keša.

### 6.5 Radio sa rezervnim URL-om
1. `playRadio(i)` → `MediaPlayer.prepareAsync` + rok od 15 s.
2. Greška ili istek roka → sledeći URL iz `urls`; ako ih nema, stanica je `dead` (prigušena, preskače se).
3. `WifiLock` i `PARTIAL_WAKE_LOCK` su aktivni samo dok svira.

---

## 7. Pogled na raspoređivanje

| Čvor | Šta je instalirano | Kako |
|---|---|---|
| Tablet CMX Aquila | `BentoHub16-nobt.apk` | `adb install -r` iz test skripte |
| Windows PC (PC) | BentoBridge u `%LOCALAPPDATA%\BentoBridge` + Python venv + autostart prečica (`pythonw`) | `BentoBridge_Instaliraj.bat` |
| Build okruženje (Linux, oblak) | aapt, javac, dalvik-exchange, zipalign, apksigner, `android.jar` (API 23 kao bootclasspath) | `./build.sh all` |
| GitHub | Izvorni kod i dokumentacija | `git push` posle svakog zadatka |


---

## 8. Opšti (presečni) koncepti

### 8.1 UI u kodu i skaliranje
Nema XML layout-a. `Ui.s(v)` pretvara dizajn jedinice (1024×720 horizontalno, 720×1024 uspravno) u piksele.
Faktor se računa iz stvarne veličine korena prikaza.

### 8.2 Vizuelni jezik „Rustic Glass"
- Pozadina: 8 dasaka oraha sa sivim podtonom, generisanih kodom (sinusna tabela, xorshift šum, fuge, sastavi),
  256×384 `RGB_565` (~196 KB), pravi se jednom i deli između rotacija.
- Svetlo po dobu dana (radijalni sjaj) + vinjeta; shaderi se prave jednom u minutu.
- Kartice: vertikalni gradijent sa 3 boje (odsjaj → dim → tamno dno), ivica od 1 px, radijus 24.
- Dugmad: kapsule. Noć: tamni orah i ćilibar.
- Font Manrope (4 debljine), smanjen na Latin + Latin Ext-A, cifre fiksne širine.

### 8.2a Vizuelni jezik „Liquid Glass" (v0.6.0, podrazumevano)
- **Izgledi:** Liquid Light (tamno mastilo `#0B1A2E` na kristalno belom staklu iznad plavog fluida), Liquid Dark (belo mastilo na dimljenom škriljcu iznad kobalt fluida), Night Amber (spavaća soba, samo prigušen ćilibar). Auto: dan → svetlo, noć (senzor/zalazak) → tamno, noć u 22–06 + `night_amber_clock` → ćilibar.
- **Teksture (`GlassBackdrop`, ~104 KB):** `sharp` 256×192 (uspravno 192×256) RGB_565: vertikalna osnova + 5 orbova (t = 1 − d²/r²), Bayer 4×4 dither; `frost` 64×64: prosek blokova, 2× box blur, vibrancy 1,32. Prave se samo pri promeni (tema/izgled, orijentacija, doba dana, vreme iz keša); pikseli se prepisuju u isti bitmap, bez `recycle()`.
- **Kartica (`LiquidGlassDrawable`):** 1) senka nadole (samo glavne kartice i Z2 trake), 2) frost `BitmapShader` mapiran na položaj kartice + lupa 1,08×, 3) telo + meniskus u jednom 4-stop gradijentu (Z1 / gusta lista / Z2), 4) rub 1 px na centrima piksela sa dijagonalnim dvostrukim odsjajem; kosina 1 px na glavnim karticama. Prekidač `USE_SHADER_FROST`.
- **Trake i kontrole:** kapsule unutar iste visine kao v0.5; „kap" ispod aktivnog taba (odvojene ivice, 240 ms, odmah na mesto posle rotacije); klizači kao kapsule (bez `clipPath`); pritisak = spuštanje 1 px.
- **Pregled bez upisa:** `preview_mode light|dark|night|rustic|off` i `preview_font` za snimke ekrana.
- **v0.6.1 boje i fontovi:** Apple sistemske boje (svetlo: label `#1C1C1E`, plava `#007AFF`, zelena `#34C759`, crvena `#FF3B30`; tamno: label `#FFFFFF`, secondary `#AEAEB2`, plava `#0A84FF`, zelena `#30D158`), neutralno staklo, Tahoe pozadine. Fontovi: Inter (najbliži SF Pro; Inter Display za brojeve), Manrope, JetBrains Mono NFM — subset Latin + Latin Ext-A, tabularne cifre, OFL.
- **Čuvar ekrana:** posle 90 s; `screensaver` = night | always | off; ćilibar na crnom noću, inače u stilu teme (deli bitmap-e pozadine).

### 8.2b „Bento Glass" (v0.7.0, podrazumevano)
- **Teme:** Bento Alabaster (svetlo: pozadina `#EFECE6`→`#D8D3C9`, mastilo `#1C1B19`/`#57534E`/`#78716C`, akcent žalfija `#2D6A4F`, stanje terakota `#B45309`) i Bento Graphite (tamno: `#171916`→`#0D0E0C`, mastilo `#F2EFE9`/`#A8A29E`, akcent mesing `#D4A359`, onlajn žalfija `#6FA68A`). Auto: dan Alabaster, noć Graphite, spavanje Night Amber.
- **Nivoi:** 1 = staklo (`Ui.hero`: vreme na HUB-u, „Sada svira"/plejer, grupa podešavanja); 2 = ravna površina (`Ui.flat`); 3 = bez okvira (tekst, linija 1 px `Ui.hairline`). Pilule samo za prave prekidače i izbore.
- **Navigacija i dok:** tabovi kao tekst + ikonica, aktivni sa podvlakom 2 px u akcentu; status (Wi-Fi, baterija, PC) kao običan tekst; donja traka 60 jedinica, plej bez diska, tanak klizač.
- **Ekrani:** HUB (sat bez kutije, vreme staklo, mejl/zadaci sa linijama), AUDIO (plejer heroj), Podešavanja (kategorije + dijagnostika kao specifikacija), FOKUS (prsten bez kutije).

### 8.2c v0.7.1: pozadina, razmaci, Mocha
- **Pozadina:** fluid 256×192 i mraz 64×64 su ARGB_8888 bez dithera; prozor `RGBA_8888`; opadanje orba (1 − d²/r²)³. (565 + Bayer šara se pri uvećanju 4× videla kao tačkice.)
- **Razmaci (4-pt mreža):** 4 · 8 · 12 · 16 · 20 · 24 · 32. Margina ekrana = razmak kartica = 16; unutrašnji razmak kartice 20; naslov → sadržaj 12; redovi 8; ikonica → tekst 8/12. Helperi `Ui.padScreen`, `Ui.padCard`, `Ui.gutter`.
- **Mocha** zamenjuje Rustic (drvo): `#2B211B`→`#15100D`, tekst `#F3E9DC`/`#C2B2A1`, akcent bakar `#D08A5C`, žalfija `#9DB48A`; Bento nivoi.

### 8.2d v0.8.0: Tokyo Night i budilnik
- **Tokyo Night** (`MODE_TOKYO`, `p.tiling`): boje folke/tokyonight „night" (`#1A1B26`, `#C0CAF5`, `#7AA2F7`, `#BB9AF7`, `#7DCFFF`, `#9ECE6A`, `#FF9E64`, `#F7768E`). Prozori bez stakla, uglovi 0, razmak 8; fokus okvir 2 px; traka kao i3bar (`1:hub`). Animacije samo u ovoj temi: prelaz radnog prostora (220 ms, `withLayer`) i „aurora" pozadina (3 × 128×128 ARGB mrlje, sin putanje, ~10 fps, bez alokacija u onDraw; pauza u onPause i čuvaru ekrana).
- **Budilnik:** izvori ton (4 ugrađena, PCM 22 050 Hz mono, ukupno ≈ 0,6 MB), radio, kiša. Ton ide kroz `AudioTrack` na STREAM_MUSIC (v0.8.1; STREAM_ALARM se na tabletu ne čuje); jačina 25 → 100 % za 90 s; radio greška/timeout → ton. Odloži 9 min (drugi PendingIntent), Ugasi (tišina svih izvora).

### 8.3 Performanse crtanja
Nula alokacija u `onDraw`; putanje ikonica se grade u `onSizeChanged` u pikselima; bez `canvas.scale`
(HWUI 4.1), bez blur-a i `clipPath`-a.

### 8.4 Otpornost i keš
Keševi (`hub_cache`, `tasks_cache`, `mail_cache`, `weather_json`) u `SharedPreferences`.
Outbox sa UUID-om za sve izmene; bridge je idempotentan.

### 8.5 Bezbednost
- Bridge prihvata samo privatne LAN adrese i komande sa dozvoljene liste.
- `/api/admin/quit` samo sa `127.0.0.1`.
- Muzika samo iz `music_dir`, uz proveru protiv „path traversal"-a.
- Gmail lozinku upisuje korisnik; `config.json` nije u git-u i lozinka se ne loguje.
- Debloat je samo spisak, bez automatskog gašenja.

### 8.6 Varijante bez Gradle-a
`build.sh nobt|bt|all` spaja `android/src/main/java/` sa `android/src/nobt/java/` ili `android/src/bt/java/`, ubacuje BT dozvolu u manifest samo za `bt`
i generiše `BuildConfig` (`HAS_BLUETOOTH`, `FLAVOR`, `VERSION`).

### 8.7 Build lanac
`aapt` → `javac` (Java 7 sintaksa) → `api16_audit.py` (`javap -c -p` + lista zabranjenih poziva; build pada na grešku)
→ `dalvik-exchange` → `zipalign` → `apksigner` (v1 + v2).

### 8.8 Testiranje
`test-radio-alarm.bat` (jedan dvoklik, ~9 min):
- instalira bridge i povezuje ADB;
- testira radio sa PC-a i instalira APK;
- snima svih 6 ekrana horizontalno i uspravno;
- pušta domaće stanice na tabletu i proverava logcat;
- meri `meminfo`, `gfxinfo` i `top`;
- vraća rotaciju kako je bila.


---

## 9. Arhitekturne odluke (ADR)

| ID | Odluka | Razlog | Posledica |
|---|---|---|---|
| ADR-01 | Bez Gradle-a, ručni build lanac | Gradle/Maven nedostupni u okruženju; projekat je mali | Brz build; audit API-ja preko `javap`-a umesto lint-a |
| ADR-02 | UI u kodu, bez XML layout-a | Brže pokretanje, manje objekata, laka rotacija | Više Java koda; pomoćne fabrike u `Ui` |
| ADR-03 | PC kao audio centar | Tablet nema BT (`pm list features`) | Tablet je daljinski upravljač + sopstveni TAB zvuk |
| ADR-04 | Bridge u Python-u | Pristup Windows API-jima, brz razvoj | RAM se drži lenjim učitavanjem modula |
| ADR-05 | Drvo generisano kodom, staklo bez blur-a | Mali-400 i 512 MB RAM-a | ~196 KB umesto velikih slika; „staklo" od gradijenata |
| ADR-06 | Outbox sa UUID-om | Izmene ne smeju da se izgube ni dupliraju | Bridge vodi `applied_ops.json` |
| ADR-07 | Vreme na bridge-u preko sirovog HTTP-a | `urllib`/`ssl` dodaju ~5 MB RAM-a | HTTPS samo kao rezerva |
| ADR-08 | Rotacija kroz ponovnu izgradnju UI-a + `Ui.flip` | Bez restarta aktivnosti i bez dupliranja layout-a | Jedan kod za obe orijentacije |
| ADR-09 | Radio sa više URL-ova i auto preskakanjem | Stanice menjaju adrese; Android 4.1 ne podržava HLS dobro | Samo HTTP MP3/AAC; mrtve stanice prigušene |
| ADR-10 | „Prelomljeno" staklo preko `BitmapShader`-a male frost teksture + vibrancy, bez blur-a | Mali-400 nema snage za pravi blur; 64×64 tekstura je 8 KB i GPU je filtrira besplatno | Utisak Liquid Glass-a u ≤ 4 prolaza; prekidač `USE_SHADER_FROST` za rezervu (samo gradijent) |

---

## 10. Zahtevi kvaliteta (scenariji i merenja)

| Scenario | Očekivano | Izmereno |
|---|---|---|
| Svi ekrani + radio + ambijent | PSS < 30 MB | **~11,4 MB PSS**, heap ~7 MB |
| Pokretanje aplikacije | < 3 s | ~1,2 s |
| Pronalaženje PC-a | < 30 s | ~10 s |
| Rad bez PC-a | Svi ekrani iz keša | Potvrđeno (v0.4.0, offline test) |
| CPU dok svira radio | < 25 % | ~10 % |
| Bridge RAM | ≤ 30 MB | 18,9 MB na startu, 24,3 MB posle vremena → ispravljeno u v0.5.1, čeka potvrdu |
| API 16 kompatibilnost | 0 zabranjenih poziva | 521 (nobt) / 528 (bt) referenci, 0 zabranjenih |

---

## 11. Rizici i tehnički dug

| Rizik | Uticaj | Mera |
|---|---|---|
| Radio stanice menjaju URL-ove | Stanica ne radi | Rezervni URL-ovi, auto preskakanje, test u svakoj verziji |
| HTTPS na Android 4.1 | Neki izvori nedostupni | HTTP gde je moguće; TLS 1.2 fabrika za vreme |
| Obsidian vault nije pronađen | Prazni zadaci i beleška | Treba tačna putanja u `config.json` (otvoreno) |
| Gubitak ključa za potpisivanje | Nemoguće ažurirati aplikaciju bez deinstalacije | Ključ van git-a, u `Downloads\BentoHub16` |
| RAM bridge-a iznad 30 MB | Prekoračen budžet | Lenjo učitavanje, HTTP bez `ssl`-a; meri se u svakom testu |
| Mali-400 artefakti `BitmapShader`-a na zaobljenim karticama | Staklo izgleda prljavo | `USE_SHADER_FROST = false` (samo gradijent) |
| HWUI 4.1 keš putanja | Stara slika ikonice posle promene veličine | Nova `Path` pri svakoj promeni (nikad u `onDraw`) |

---

## 12. Rečnik

| Pojam | Značenje |
|---|---|
| API 16 | Android 4.1 (Jelly Bean) |
| BentoBridge | Pomoćni Python program na PC-u |
| Outbox | Red izmena sa tableta koje čekaju PC; svaka ima UUID |
| SMTC | Windows System Media Transport Controls (šta svira na PC-u) |
| MCI | Windows Media Control Interface (puštanje fajlova) |
| PSS | Proportional Set Size: mera RAM-a procesa na Android-u |
| nobt / bt | Varijanta bez / sa Bluetooth-om |
| Dizajn jedinica | Jedinica dužine skalirana na ekran (`Ui.s`) |
| Rustic Glass | Vizuelni stil: drvo oraha + matirano staklo |
| ADR | Architecture Decision Record (zapis arhitekturne odluke) |

---

## Dodatak A: Istorija verzija

| Verzija | Sadržaj |
|---|---|
| 0.1.x | Faza 1: Bento UI, FOKUS, podešavanja, sistemske funkcije |
| 0.2.x | AUDIO tab kao daljinski za PC; BentoBridge; potvrđeno na uređaju |
| 0.3.0 | Live vreme, Obsidian, Gmail, autostart |
| 0.4.0 | nobt/bt, direktno vreme, 24 h grafik, auto noć, TAB zvuk, PC Deck, swipe, FOKUS log, brifing; test prošao |
| 0.5.0 | Rustic Glass, rotacija, radio sa rezervnim URL-ovima; rotacija potvrđena |
| 0.5.1 | Stvarna visina uspravno, dimljeno staklo, 32 stanice, bridge vreme bez `ssl`-a |
| 0.5.2 | Gornja traka: nivo baterije umesto temperature (temperatura samo kao upozorenje ≥ 40 °C) |
| 0.5.3 | Budilnik, dnevna beleška jednim dodirom, Google Kalendar, rokovi, FOKUS statistika; ispravke ikonica uspravno |
| 0.5.4 | Plejer na posebnoj niti (Amlogic AmSuperPlayer blokira), ikonice donje trake i FOKUS uspravno |
| 0.6.0 | Liquid Glass: Light + Dark + Night Amber, Rustic ostaje; frost `BitmapShader`, „kap" tab, Control Center klizači, Tema/Izgled |
| 0.6.1 | Apple boje, fontovi Inter / Manrope / JetBrains Mono NFM, čuvar ekrana u stilu teme |
| 0.6.2 | Tabovi sa ikonicama i Apple bojama, obojena „kap", čuvar ekrana u Podešavanjima, noć po zalasku sunca (nema senzora svetla) |
| 0.6.3 | Pun ekran uz root (SystemUI), manje internet saobraćaja bridge-a (20/10/30 min, gzip, 304, brojač bajtova) |
| 0.6.4 | Test: tablet nema root (traka ostaje); klizači ≤ 24 jedinice, plava ispuna u svetlom izgledu |
| 0.9.1 | MIT licenca; noćni režim Auto (senzor: svetlo + svetlina; bez senzora: zalazak); pregled dana 60 s |
| 0.9.0 | Priprema za v1.0: runda 3 + UI dizajn pregled (skrol, uspravni HUB, bez žargona, mirna traka) |
| 0.8.2 | UI runda 2 (mreža 7/5, skala naslova, skrol, prazna stanja) + optimizacija (curenje UI-a, mrtav kod) |
| 0.8.1 | Budilnik na STREAM_MUSIC, ekran budilnika, UI runda (čitljivost, skrol, prazna stanja) |
| 0.8.0 | Tokyo Night (i3/Wayland, živa pozadina) + budilnik sa ugrađenim tonovima, Odloži/Ugasi |
| 0.7.1 | Glatka pozadina (ARGB_8888), jedna skala razmaka, Mocha umesto drveta |
| 0.7.0 | Bento Glass (Alabaster + Graphite), 3 nivoa površina, mirna navigacija i dok, preuređena Podešavanja |

## Dodatak B: Istorija dokumenta

| Verzija | Datum | Izmena |
|---|---|---|
| 1.0 | 2026-12-21 | Prva verzija po arc42 šablonu (zamenjuje `KAKO_JE_NAPRAVLJENO.md`) |
| 1.1 | 2026-12-21 | v0.5.3: FR-11–FR-14, kalendar, budilnik, RAM cilj bridge-a 30 MB |
| 1.2 | 2026-12-21 | v0.6.0: Liquid Glass (8.2a), ADR-10, uklonjen `PlaceholderScreen` |
| 1.3 | 2026-12-21 | v0.6.1: Apple boje, fontovi, čuvar ekrana |
| 1.9 | 2026-12-21 | v0.9.0 |
| 1.8 | 2026-12-21 | v0.8.2 |
| 1.7 | 2026-12-21 | v0.8.1 |
| 1.6 | 2026-12-21 | v0.8.0 (8.2d) |
| 1.5 | 2026-12-21 | v0.7.1 (8.2c) |
| 1.4 | 2026-12-21 | v0.7.0: Bento Glass (8.2b) |
