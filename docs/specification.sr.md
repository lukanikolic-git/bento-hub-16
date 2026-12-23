# Bento Hub 16: tehnička specifikacija

| Polje | Vrednost |
|---|---|
| Oznaka dokumenta | BH16-TS-001 |
| Verzija dokumenta | 2.0 |
| Verzija softvera | 0.9.x |
| Datum | 22. decembar 2026. |
| Šablon | arc42, usklađen sa ISO/IEC/IEEE 42010 |
| Engleska verzija | [specification.md](specification.md) |

---

## 1. Uvod i ciljevi

### 1.1 Namena
Bento Hub 16 pretvara stari Android tablet u kontrolnu tablu za zid ili sto koja je stalno uključena. Prikazuje
sat, vremensku prognozu, zadatke i beleške iz Obsidiana, nepročitanu Gmail poštu i FOKUS tajmer, pušta radio i
lokalni zvuk, radi kao budilnik i kao daljinski upravljač za medije na računaru. Opcioni prateći program,
BentoBridge, radi na Windows-u, obezbeđuje podatke i izvršava komande.

### 1.2 Funkcionalni zahtevi

| ID | Zahtev |
|---|---|
| FR-01 | HUB ekran: sat, datum, sledeći događaj, prognoza sa grafikonom za 24 h i savetom, beleška, pošta, zadaci, fokus |
| FR-02 | Upravljanje medijima na računaru: šta svira, pusti/pauza/sledeća/prethodna, premotavanje, jačina, YouTube pretraga, muzička biblioteka |
| FR-03 | Zvuk na tabletu: lokalna muzika, HTTP radio (30+ stanica sa rezervnim adresama), ambijentalni zvuci, tajmer za spavanje |
| FR-04 | Obsidian: dnevna beleška, brze beleške, zadaci (prevlačenjem se označavaju), dnevnik fokusa, sledeći događaj |
| FR-05 | Gmail: najnovije nepročitane poruke; sklanjanje poruke je podrazumevano ne označava kao pročitanu |
| FR-06 | FOKUS tajmer, 5–90 minuta, vezan za trenutni zadatak, sa statistikom za 7 dana |
| FR-07 | Automatski noćni režim po senzoru svetla (uz svetlinu ekrana) ili po zalasku sunca; topli noćni sat |
| FR-08 | Horizontalni i uspravni položaj bez ponovnog pokretanja aktivnosti |
| FR-09 | Rad bez mreže: keš, direktna prognoza posle 30 minuta, red čekanja (outbox) za izmene |
| FR-10 | Jutarnji pregled dana između 06:00 i 11:00, sam se zatvara posle 60 sekundi |
| FR-11 | Budilnik sa ugrađenim tonovima, radijom ili kišom; postepeno pojačavanje; odlaganje; radi i posle restarta |
| FR-12 | Dnevna beleška jednim dodirom, iz šablona vault-a |
| FR-13 | Google Kalendar (privatni ICS) kao izvor sledećeg događaja |
| FR-14 | Rokovi iz celog vault-a |
| FR-15 | Lokacija za prognozu se podešava u konfiguraciji bridge-a |

### 1.3 Ciljevi kvaliteta

| # | Cilj | Mera |
|---|---|---|
| Q1 | Mala potrošnja resursa | Tablet: PSS ispod 30 MB (izmereno oko 17 MB), Java heap najviše 25 MB; bridge najviše 30 MB (gornja granica 50 MB) |
| Q2 | Glatkoća na slabom hardveru | Bez alokacija u `onDraw`; bez blur-a i `clipPath`; plitko stablo prikaza |
| Q3 | Pouzdanost bez računara | Svaki ekran radi iz keša; nijedna izmena se ne gubi |
| Q4 | Kompatibilnost sa API 16 | Nula poziva iznad API 16, automatska provera pri svakom build-u |
| Q5 | Jednostavna upotreba | Instalacija i testovi jednim klikom na Windows-u; dokumentacija prati kod |

---

## 2. Ograničenja

### 2.1 Tehnička ograničenja

| ID | Ograničenje | Posledica |
|---|---|---|
| C-01 | Android 4.1 (API 16) kao minimum | Bez AndroidX, Jetpack, Material, ConstraintLayout, RecyclerView, Play Services, OkHttp, VectorDrawable, RippleDrawable, `setElevation`, `java.time`, lambdi i stream-ova |
| C-02 | Uređaji sa 512 MB RAM-a i heap ograničenjem od 48 MB | Bez biblioteka, bez velikih slika, `largeHeap=false` |
| C-03 | Dvojezgarni Cortex-A9 i GPU klase Mali-400 | Bez blur-a, `clipPath` i `BlurMaskFilter`; bez `canvas.scale` za putanje |
| C-04 | Bluetooth možda ne postoji | Zvuk može da ide preko računara; Bluetooth nije obavezan |
| C-05 | Stari TLS na Androidu 4.1 | Običan HTTP gde je moguće; TLS 1.2 kao rezerva za prognozu |
| C-06 | Immersive režim ne postoji pre Androida 4.4 | Tema preko celog ekrana i prigušena sistemska traka; bez root-a traka ostaje vidljiva |
| C-07 | Senzor svetla možda ne postoji | Noćni režim se tada ravna po zalasku sunca |
| C-08 | Internet saobraćaj računara mora biti mali | Retki intervali, gzip, uslovni GET, brojač bajtova |

### 2.2 Konvencije
- Windows skripte se pokreću dvoklikom: CRLF kraj reda, bez `|`, prozor ostaje otvoren pri grešci.
- Ključ za potpisivanje i `config.json` nikad ne ulaze u kontrolu verzija.

---

## 3. Kontekst i obuhvat

### 3.1 Poslovni kontekst

```
                 ┌──────────────┐
  Korisnik ─────▶│  Bento Hub   │  (tablet: dodir, gleda se sa daljine)
                 │  (tablet)    │
                 └──────┬───────┘
                        │ LAN (Wi-Fi)
                 ┌──────▼───────┐        ┌───────────────────┐
                 │  BentoBridge │───────▶│ Open-Meteo        │ prognoza
                 │  (Windows PC)│───────▶│ Gmail IMAP        │ pošta
                 └──────┬───────┘───────▶│ Google Kalendar   │ ICS
                        │                └───────────────────┘
          ┌─────────────┼────────────────┐
   Obsidian vault   Medijske sesije   Muzika na PC-u
   (Markdown)       (SMTC, Core Audio) (MCI)

Tablet direktno: Open-Meteo (rezerva), HTTP radio stanice.
```

### 3.2 Tehnički kontekst

| Interfejs | Protokol | Port | Smer |
|---|---|---|---|
| Pronalaženje računara | UDP broadcast | 47016 | Tablet → LAN, bridge odgovara |
| Bridge API | HTTP/1.0 + JSON | 47017 | Tablet → bridge |
| Prognoza | HTTP (HTTPS kao rezerva) | 80 / 443 | Bridge → Open-Meteo; tablet direktno posle 30 min |
| Pošta | IMAPS | 993 | Bridge → Gmail |
| Kalendar | HTTPS (ICS) | 443 | Bridge → Google Kalendar |
| Radio | HTTP (Icecast / Shoutcast) | razni | Tablet → stanice |
| Ručna adresa bridge-a | Android broadcast `SET_BRIDGE` | – | ADB → tablet |
| Instalacija i testovi | ADB (USB ili TCP) | 5555 | Računar → tablet |

---

## 4. Strategija rešenja

| Odluka | Pristup | Cilj |
|---|---|---|
| Platforma | Čist Android SDK, Java 7 sintaksa, bez biblioteka | Q1, Q4 |
| UI | Pravi se u kodu; skaliranje dizajn-jedinica; sopstveni Canvas prikazi | Q1, Q2 |
| Izgled | Staklo od gradijenata i male frost teksture, bez blur-a | Q1, Q2 |
| Podela posla | Računar radi medijske sesije, vault, poštu i kalendar; tablet je tanak klijent | Q1, Q3 |
| Otpornost | Keš svuda; UUID outbox; direktna prognoza kao rezerva | Q3 |
| Build | Lanac alata preko skripte, bez Gradle-a, uz `javap` proveru | Q4 |
| Upotreba | Skripte za instalaciju, autostart i testove na Windows-u | Q5 |

---

## 5. Pogled na gradivne blokove

### 5.1 Nivo 1: sistem

| Blok | Tehnologija | Veličina |
|---|---|---|
| Aplikacija za tablet (`io.github.bentohub`) | Java 7 sintaksa, Android SDK, API 16 | oko 48 fajlova, 9.500 linija; APK oko 1 MB sa fontovima i tonovima |
| BentoBridge | Python 3.12 u virtuelnom okruženju | 8 modula, oko 1.800 linija |
| Skripte | Windows Batch + ADB + curl; Bash + Python za build | instalacija, autostart, ADB preko Wi-Fi-ja, testovi, build, provera |

### 5.2 Nivo 2: aplikacija za tablet

| Paket | Sadržaj | Odgovornost |
|---|---|---|
| `ui` | MainActivity, HubScreen, TasksScreen, NotesScreen, AudioScreen, FocusScreen, SettingsScreen, TopBar, AudioBar, NightClockView, BriefingView, Ui, Palette, TimeFmt, GlassBackdrop | Jedna aktivnost sa šest ekrana, trake, teme, skaliranje |
| `views` | BackgroundView, IconView, WeatherChartView, RingView, FocusWeekView, SwipeRow, LevelBar, ToggleView, TightText, LiquidGlassDrawable | Sopstveno crtanje na Canvas-u |
| `weather` | WeatherStore, Forecast, WeatherAdvice, WeatherInfo | Prognoza, keš, savet, direktno preuzimanje |
| `audio` | Plejer tableta, ambijentalni sintetizator, tonovi budilnika, audio uređaji | Radio sa rezervnim adresama, lokalni fajlovi, sinteza |
| `sync` | PcBridge, BridgeConfigReceiver | Pronalaženje, HTTP klijent, outbox, keš |
| `sys` | NightController, PixelShifter, IdleWatcher, BatteryMonitor, ConnectivityMonitor, SystemBar, AlarmClock, AlarmReceiver | Senzori, sistemski događaji, budilnik |
| `data` | Prefs, FocusTimer, DailyNote | Podešavanja i stanje |

### 5.3 Nivo 2: BentoBridge

| Modul | Odgovornost |
|---|---|
| `bento_bridge.py` | HTTP server i ruter, UDP odgovor, LAN filter, jedna instanca, beleženje memorije |
| `media_pc.py` | SMTC, Core Audio (comtypes + pycaw interfejsi), MCI plejer, akcije na računaru, CPU i RAM preko ctypes |
| `bento_weather.py` | Open-Meteo preko običnog HTTP soketa, HTTPS kao rezerva |
| `bento_vault.py` | Čitanje Obsidiana, atomski upis, idempotentne operacije (`applied_ops.json`), rokovi sa mtime kešom, FOKUS nedelja, dnevna beleška iz šablona |
| `bento_mail.py` | Gmail IMAP (UID, `BODY.PEEK`) |
| `bento_calendar.py` | ICS parser red po red, ponavljanja (RRULE, EXDATE), sledeći događaj, bez tzdata zavisnosti |
| `bento_config.py` | Podrazumevane vrednosti, dopisivanje ključeva u `config.json`, pretraga lokacije |
| `bento_mem.py` | `GetProcessMemoryInfo` i brojač mrežnih bajtova |

HTTP API je opisan u [architecture.md](architecture.md#http-api-overview).

---

## 6. Pogled na izvršavanje

### 6.1 Pronalaženje računara i status
1. Tablet šalje UDP broadcast na port 47016; bridge odgovara imenom i HTTP portom.
2. Na svake 2 sekunde `PcBridge` poziva `GET /api/status` na `HandlerThread`-u i pravi nepromenljiv `Status`.
3. UI nit ga prima preko `Handler`-a i osvežava samo prikaze koji su se promenili.
4. Posle tri neuspeha računar se prikazuje kao nedostupan, a pronalaženje se ponavlja na svakih 5 sekundi.

### 6.2 Označavanje zadatka (outbox)
1. Korisnik prevuče zadatak; pojavljuju se animacija i „Poništi" na 5 sekundi.
2. Posle 5 sekundi operacija `{uuid, op: toggle, ...}` se upisuje u outbox (`SharedPreferences`).
3. Kada je računar dostupan, outbox se šalje redom; bridge proverava `applied_ops.json` i primenjuje samo nove
   operacije.
4. Upis u vault je atomski (privremeni fajl i `os.replace`).

### 6.3 Prognoza bez računara
1. Tablet uvek prikazuje prognozu iz keša sa njenom starošću.
2. Ako bridge nije dostupan duže od 30 minuta, `WeatherStore` preuzima Open-Meteo preko HTTP-a, zatim preko
   HTTPS-a sa TLS 1.2 fabrikom soketa.
3. Rezultat se svodi na isti oblik kao odgovor bridge-a.

### 6.4 Rotacija
1. Aktivnost se ne pokreće ponovo (`configChanges`).
2. `onConfigurationChanged` → `Ui.init` → `buildUi()`; korenski prikaz meri stvarni prostor i po potrebi se
   ponovo gradi.
3. `Ui.flip` pretvara dvokolonske redove u kolone; podaci se ponovo primenjuju iz keša.
4. Pre ponovne izgradnje `releaseUi()` zaustavlja animatore i oslobađa fokus kako bi staro stablo bilo
   oslobođeno.

### 6.5 Radio sa rezervnim adresama
1. `playRadio(i)` → `MediaPlayer.prepareAsync` sa vremenskim ograničenjem od 15 sekundi, na posebnoj niti jer
   neki plejeri proizvođača dugo blokiraju.
2. Pri grešci ili isteku vremena pokušava se sledeća adresa; kada ih nema, stanica se označava kao nedostupna,
   prigušuje i preskače.
3. Wi-Fi i delimični wake lock drže se samo dok zvuk svira.

### 6.6 Budilnik
1. `AlarmClock` zakazuje sledeće buđenje preko `AlarmManager`-a; `AlarmReceiver` ga ponovo zakazuje posle
   pokretanja uređaja.
2. Kada budilnik zazvoni, ekran se uključuje i pojavljuje se neproziran ekran budilnika preko celog ekrana.
3. Izvor svira na `STREAM_MUSIC` i pojačava se od 25 % do 100 % za 90 sekundi. Ako radio ne radi, pušta se
   ugrađeni ton.
4. Odlaganje (9 minuta) ima svoj pending intent; „Ugasi" zaustavlja sve izvore i prikazuje pregled dana.

### 6.7 Noćni režim
1. Sa senzorom svetla: tema se menja po svetlu u prostoriji, a svetlina ekrana prati četiri stepena
   (ispod 5 lx 15 %, ispod 40 lx 35 %, ispod 250 lx 60 %, inače sistemska svetlina).
2. Bez senzora svetla: tema se menja pri lokalnom zalasku i izlasku sunca iz prognoze (21:00–07:00 kada
   prognoza nije dostupna).
3. U vreme spavanja čuvar ekrana prikazuje prigušen ćilibarni sat na crnoj pozadini.

---

## 7. Pogled na raspoređivanje

| Čvor | Instalirano | Kako |
|---|---|---|
| Android tablet | `bento-hub-16-en.apk` / `-sr.apk` | `adb install -r` ili `install-app.bat` |
| Windows računar | BentoBridge u `%LOCALAPPDATA%\BentoBridge` sa Python virtuelnim okruženjem i skrivenim autostartom | `install-bridge.bat` |
| Build računar (Linux) | aapt, javac, dalvik-exchange, zipalign, apksigner, `android.jar` (API 23 kao boot class path) | `scripts/build-apk.sh` |
| GitHub | Izvorni kod, dokumentacija, izdanja | Izdanja sadrže APK i kontrolne sume |

---

## 8. Zajednički koncepti

### 8.1 UI u kodu i skaliranje
Nema XML rasporeda. `Ui.s(v)` pretvara dizajn-jedinice (1024×720 horizontalno, 720×1024 uspravno) u piksele,
prema stvarnoj veličini korenskog prikaza, pa je podržana svaka rezolucija i gustina.

### 8.2 Vizuelni jezik

**Teme**

| Tema | Karakter |
|---|---|
| Bento Glass (podrazumevana) | Svetla „Alabaster" (topli kamen, tekst boje mastila, akcenat žalfija `#2D6A4F`) i tamna „Graphite" (dimljeni grafit, akcenat mesing `#D4A359`); staklo samo za glavne zone |
| Liquid Glass | Prava crna tamna i neutralno siva svetla varijanta sa slojevitim staklenim površinama |
| Mocha | Tamna kafa i kakao, krem tekst, bakarni akcenat `#D08A5C` |
| Tokyo Night | Stil prozorskog menadžera: oštri uglovi, razmak 8, fokus okvir 2 u `#7AA2F7`, traka radnih prostora, animirana pozadina oko 10 fps |
| Night Amber | Režim za spavaću sobu: prigušen ćilibar na crnom, automatski noću |

**Nivoi površina:** 1 = staklo (`Ui.hero`: prognoza, plejer, grupa podešavanja); 2 = ravna površina (`Ui.flat`);
3 = bez okvira (tekst i linija `Ui.hairline` debljine 1). Pilule samo za prave prekidače i izbore.

**Crtanje stakla:** fluidna pozadina 256×192 i frost tekstura 64×64 (ARGB_8888, bez dithera, prozor RGBA_8888)
prave se jednom i ponovo koriste. `LiquidGlassDrawable` crta meku senku (samo glavne površine), frost kroz
`BitmapShader` mapiran na položaj kartice sa lupom 1,08×, telo i meniskus u jednom gradijentu i rub od 1 piksela
na centrima piksela. `GlassBackdrop.USE_SHADER_FROST` prelazi na same gradijente ako GPU pokaže artefakte.

**Razmaci:** skala od 4 tačke (4 · 8 · 12 · 16 · 20 · 24 · 32). Margina ekrana = razmak kartica = 16; unutrašnji
razmak kartice 20; naslov → sadržaj 12. Mreža 7/5; naslovi 28 / 20 / 15–16; najmanji tekst 13; ciljevi dodira
najmanje 44.

**Fontovi:** Inter (podrazumevano, Inter Display za velike brojeve), Manrope i JetBrains Mono Nerd Font Mono;
svi smanjeni na latinicu i Latin Extended-A sa ciframa iste širine; SIL OFL 1.1.

### 8.3 Performanse crtanja
Bez alokacija u `onDraw`; putanje ikonica se prave u `onSizeChanged` u pikselima; bez `canvas.scale` za putanje;
pri svakoj promeni geometrije pravi se nov `Path` objekat. Trake se ponovo crtaju samo kada im se sadržaj promeni.

### 8.4 Otpornost i keš
Keš (`hub_cache`, `tasks_cache`, `mail_cache`, `weather_json`) je u `SharedPreferences`. Svaka izmena ide kroz
UUID outbox, a bridge primenjuje operacije idempotentno.

### 8.5 Bezbednost
- Bridge prima samo privatne, loopback i link-local adrese i komande sa liste dozvoljenih.
- `/api/admin/quit` se prihvata samo sa istog računara.
- Muzika se servira samo iz `music_dir`, uz proveru putanje (path traversal).
- Pošta koristi app-lozinku koja postoji samo u `config.json`, a on nije u git-u; lozinka se nikad ne upisuje u log.
- Pošta se čita sa `BODY.PEEK`; označavanje kao pročitano zahteva `gmail_allow_mark_read`.

### 8.6 Lanac build-a
`aapt` → `javac` (Java 7 sintaksa) → `api16-audit.py` (`javap -c -p` sa listom zabranjenih poziva; svaki pogodak
obara build) → `dalvik-exchange` → `zipalign` → `apksigner` (v1 + v2). `BuildConfig` generiše build skripta.

### 8.7 Testiranje
`test-tablet.bat` instalira APK preko ADB-a, snima svaki ekran u svakoj temi u oba položaja, otvara ekran
budilnika i prikuplja `meminfo`, `gfxinfo` i `top`. `test-radio-alarm.bat` proverava radio stanice sa računara,
pušta stanice na tabletu i pregleda logcat. Oba vraćaju podešavanje rotacije i ne upisuju podešavanja aplikacije
(`preview_mode`, `preview_font`).

---

## 9. Arhitektonske odluke

| ID | Odluka | Obrazloženje | Posledica |
|---|---|---|---|
| ADR-01 | Bez Gradle-a; lanac alata preko skripte | Mali projekat; Gradle i današnji dodaci teško ciljaju API 16 | Brz build; provera API-ja preko `javap` umesto lint-a |
| ADR-02 | UI u kodu, bez XML rasporeda | Brže pokretanje, manje objekata, jednostavna rotacija | Više Java koda; pomoćne funkcije u `Ui` |
| ADR-03 | Računar kao centar za medije i podatke | Pristupni podaci ostaju na računaru; tableti mogu biti bez Bluetooth-a i modernog TLS-a | Tablet je daljinski plus sopstveni zvuk |
| ADR-04 | Bridge u Python-u | Pristup Windows API-jima, brz razvoj | Memorija mala zahvaljujući lenjom učitavanju |
| ADR-05 | Staklo bez blur-a | Slab GPU i 512 MB RAM-a | Staklo od gradijenata i male teksture |
| ADR-06 | UUID outbox | Izmene ne smeju da se izgube ni udvostruče | Bridge vodi `applied_ops.json` |
| ADR-07 | Prognoza na bridge-u preko običnog HTTP-a | `ssl` dodaje oko 5 MB RAM-a | HTTPS samo kao rezerva |
| ADR-08 | Rotacija ponovnom izgradnjom UI-ja i `Ui.flip` | Bez restarta aktivnosti i dupliranih rasporeda | Jedan put kroz kod za oba položaja |
| ADR-09 | Radio sa više adresa i automatskim preskakanjem | Stanice menjaju adrese; HLS je nepouzdan na 4.1 | Samo HTTP MP3/AAC; neispravne stanice prigušene |
| ADR-10 | Frost tekstura kroz `BitmapShader` | Pravi blur je preskup; tekstura 64×64 je sićušna, a GPU filtriranje besplatno | Izgled stakla u najviše četiri prolaza; prekidač za rezervu |
| ADR-11 | Sav zvuk na `STREAM_MUSIC` | `STREAM_ALARM` se na nekim tabletima skoro ne čuje | Jačina budilnika prati jačinu medija |
| ADR-12 | Jedan univerzalni APK | Jednostavnija izdanja; opcioni hardver se otkriva tokom rada | Bluetooth i senzor svetla označeni kao neobavezni |
| ADR-13 | Lokacija u konfiguraciji bridge-a | Nema tvrdo upisanog grada; radi svuda | Komanda `set-location` pronalazi koordinate po nazivu mesta |

---

## 10. Scenariji kvaliteta i merenja

Referentni uređaj: Android 4.1.1, dvojezgarni Cortex-A9, Mali-400, 1024×768, 512 MB RAM-a, bez Bluetooth-a,
bez senzora svetla.

| Scenario | Očekivano | Izmereno |
|---|---|---|
| Svi ekrani, radio i ambijent | PSS ispod 30 MB | oko 17 MB PSS, heap oko 8,5 MB |
| Pokretanje | ispod 3 s | oko 1,2 s |
| Pronalaženje računara | ispod 30 s | oko 10 s |
| Bez mreže | Svi ekrani iz keša | Potvrđeno |
| CPU dok svira radio | ispod 25 % | oko 10 % |
| CPU u mirovanju | – | 1–3 % (animirana pozadina Tokyo Night oko 8 %) |
| Memorija bridge-a | najviše 30 MB | oko 19 MB na startu, 23–24 MB u radu |
| Kompatibilnost sa API 16 | nula zabranjenih poziva | oko 520 referenci, nula zabranjenih |
| Čujnost tona budilnika | čuje se svaki put | 15 od 15 testova |

---

## 11. Rizici i tehnički dug

| Rizik | Uticaj | Ublažavanje |
|---|---|---|
| Radio stanice menjaju adrese | Stanica prestaje da radi | Rezervne adrese, preskakanje, provera u testu radija |
| HTTPS na Androidu 4.1 | Neki izvori nedostupni | Običan HTTP gde je moguće; TLS 1.2 za prognozu |
| Obsidian vault nije pronađen | Prazni zadaci i beleške | Automatska pretraga i ponovni pokušaj; razlog u logu |
| Gubitak ključa za potpisivanje | Nadogradnja zahteva deinstalaciju | Ključ van repozitorijuma, uz rezervnu kopiju |
| Memorija bridge-a iznad 30 MB | Prekoračen budžet | Lenjo učitavanje, HTTP bez `ssl`; meri se u svakom testu |
| Artefakti `BitmapShader`-a na nekim GPU-ovima | Prljavo staklo | `USE_SHADER_FROST = false` |
| Keš putanja u renderu Androida 4.1 | Zastarela ikonica posle promene veličine | Nova `Path` pri svakoj promeni, nikad u `onDraw` |

---

## 12. Rečnik

| Pojam | Značenje |
|---|---|
| API 16 | Android 4.1 (Jelly Bean) |
| BentoBridge | Prateći Python program na računaru |
| Outbox | Red izmena sa tableta koje čekaju računar; svaka ima UUID |
| SMTC | Windows System Media Transport Controls |
| MCI | Windows Media Control Interface (puštanje fajlova) |
| PSS | Proportional Set Size, mera memorije Android procesa |
| Dizajn-jedinica | Jedinica dužine skalirana prema ekranu (`Ui.s`) |
| ADR | Zapis arhitektonske odluke (Architecture Decision Record) |

---

## Dodatak: istorija dokumenta

| Verzija | Datum | Izmena |
|---|---|---|
| 1.0 | 2026-12-21 | Prva verzija po arc42 šablonu |
| 1.1–1.9 | 2026-12-21 | Dopune za izdanja od 0.5.3 do 0.9.0 |
| 2.0 | 2026-12-22 | Pripremljeno za javno izdanje: univerzalni APK, novi ID aplikacije, lokacija u konfiguraciji, aktuelne teme |

Istorija izdanja je u [CHANGELOG.md](../CHANGELOG.md).
