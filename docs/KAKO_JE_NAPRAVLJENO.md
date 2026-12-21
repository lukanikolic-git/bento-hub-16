# Bento Hub 16: kako je napravljen

> Tehnički izveštaj o tome **kako** je aplikacija napisana: jezici, arhitektura, metode, alati i odluke.
> Stanje: **v0.5.1** (21. decembar 2026). Repo: `lukanikolic-git/bento-hub-16`.
> korisnik (korisnik) nije pisao kod. Ceo kod, build, testove i dokumentaciju napravio je developer (developer).
> korisnik je odobravao faze, pokretao test skripte dvoklikom i davao povratne informacije.

---

## 1. Ukratko

| Šta | Vrednost |
|---|---|
| Uređaj | CMX Aquila 080-0508, Android **4.1.1 (API 16)**, 2× Cortex-A9, Mali-400, 428 MB RAM, ekran 1024×768, **bez Bluetooth-a** |
| Aplikacija na tabletu | **Java 7**, čist Android SDK (bez biblioteka), 43 fajla, ~7 300 linija |
| Program na PC-u (BentoBridge) | **Python 3.12**, 7 modula, ~1 300 linija |
| Test i instalacija | **Windows Batch** (.bat), 11 skripti, ~1 000 linija + ADB |
| Build sistem | **Bash** + mali Python alat za proveru API-ja, **bez Gradle-a** |
| Veličina APK-a | **~234 KB** (od toga ~258 KB fontova pre kompresije) |
| RAM na tabletu | **~11,4 MB PSS** (sa svim ekranima, radiom i ambijentom) |
| RAM na PC-u | ~19 MB na startu, cilj ≤ 20 MB (max 50 MB) |
| Faze | Faza 1 → v0.2.1 → Faze 2–4 (v0.4.0) → v0.5.x (radio, rotacija, Rustic Glass) |

---

## 2. Polazna ograničenja (i zašto su sve odluke takve kakve jesu)

Tablet je star i slab, pa su ograničenja uslovila skoro svaku tehničku odluku:

1. **API 16 (Android 4.1).** Nema AndroidX, Jetpack, Material, ConstraintLayout, RecyclerView, ViewPager2,
   Google Play Services, modernog OkHttp-a ni Retrofit-a, VectorDrawable-a, RippleDrawable-a, `setElevation`-a,
   `java.time`-a, lambdi ni Stream API-ja. Sve je napisano „ručno" na čistom Android SDK-u iz 2012.
2. **512 MB RAM-a** (428 MB vidljivo). Cilj za Java heap je < 25–30 MB, a postignuto je ~7 MB heap-a i ~11 MB ukupno.
3. **Slab GPU (Mali-400).** U `onDraw` nema nijedne alokacije. Nema `clipPath`, nema `BlurMaskFilter`,
   hijerarhija prikaza je plitka i nema velikih slika.
4. **Nema Bluetooth-a.** Zvuk zato ide preko PC-a, a tablet postaje daljinski upravljač (+ sopstveni „TAB" zvuk).
5. **korisnik ne piše kod.** Sve mora da se pokreće **jednim dvoklikom** na Windows-u, a rezultati testova se

---

## 3. Jezici i zašto baš oni

| Jezik | Gde | Zašto |
|---|---|---|
| **Java 7** (sintaksa) | Android aplikacija (`src/`, `src-nobt/`, `src-bt/`) | Jedini realan izbor za API 16 bez biblioteka. Kompajlira se `javac`-om sa `android.jar` kao bootclasspath, bez lambdi i Stream-a. |
| **XML** | `AndroidManifest.xml`, `res/values/values.xml` | Minimalno: manifest, tema i jedna boja. **Ceo UI se gradi u kodu**, bez XML layout-a (brže pokretanje, manje inflacije). |
| **Python 3.12** | BentoBridge (PC) | Brz razvoj, dobar pristup Windows API-jima (pywinrt, comtypes, ctypes), mali RAM uz lenjo učitavanje modula. |
| **Windows Batch** | `win/*.bat` | Radi na svakom Windows-u bez instalacije; korisnik samo uradi dvoklik. |
| **JSON** | `assets/radio.json`, `bridge/config.json`, API između tableta i PC-a | Jednostavan format koji Android 4.1 (`org.json`) i Python čitaju bez dodatnih biblioteka. |
| **Markdown** | README, developer.md, docs/ | Dokumentacija na GitHub-u. |

---

## 4. Arhitektura sistema

```
┌──────────────────────────── TABLET (Android 4.1) ────────────────────────────┐
│  MainActivity (jedna aktivnost, 6 ekrana)                                    │
│   ├─ ui/      ekrani: HUB · ZADACI · BELEŠKE · AUDIO · FOKUS · PODEŠAVANJA    │
│   ├─ views/   sopstveni prikazi: pozadina od drveta, ikonice, grafik, prsten │
│   ├─ weather/ prognoza, saveti, direktno preuzimanje (rezerva)               │
│   ├─ audio/   TAB zvuk: lokalna muzika, radio, ambijent-sintisajzer          │
│   ├─ sync/    PcBridge: pronalaženje PC-a, HTTP klijent, Outbox, keš         │
│   ├─ sys/     baterija, Wi-Fi, noćni senzor, pomeranje piksela, neaktivnost  │
│   └─ data/    podešavanja, FOKUS tajmer, dnevna beleška                      │
└────────────────────┬─────────────────────────────────────────────────────────┘
                     │ UDP broadcast 47016 (pronalaženje)
                     │ HTTP/JSON 47017 (status svake 2 s, komande, podaci)
┌────────────────────┴──────────── PC (Windows, BentoBridge) ──────────────────┐
│  bento_bridge.py   HTTP server, ruter, bezbednost (samo privatni LAN)       │
│  media_pc.py       SMTC (šta svira), Core Audio (jačina), MCI plejer, Deck   │
│  bento_weather.py  Open-Meteo za Beograd                                        │
│  bento_vault.py    Obsidian vault: dnevna beleška, zadaci, fokus log         │
│  bento_mail.py     Gmail preko IMAP-a (app-lozinka u config.json)           │
│  bento_config.py   podešavanja · bento_mem.py merenje RAM-a                 │
└──────────────────────────────────────────────────────────────────────────────┘
```

### 4.1 Paketi aplikacije (`io.github.bentohub`)

| Paket | Fajlovi | Uloga |
|---|---|---|
| `ui` | MainActivity, HubScreen, TasksScreen, NotesScreen, AudioScreen, FocusScreen, SettingsScreen, TopBar, AudioBar, NightClockView, BriefingView, Ui, Palette, TimeFmt | Ekrani, gornja i donja traka, paleta boja, skaliranje |
| `views` | BackgroundView, IconView, WeatherChartView, RingView, SwipeRow, LevelBar, ToggleView, TightText | Sopstveni prikazi koji se crtaju na `Canvas`-u |
| `weather` | WeatherStore, Forecast, WeatherAdvice, WeatherInfo | Prognoza, keš, saveti na srpskom, direktan poziv ka Open-Meteo |
| `audio` | TabAudio, AmbientSynth, AudioController, AudioDeviceHook | Zvuk na tabletu, sintisajzer kiše i šuma, interfejs za BT |
| `sync` | PcBridge, BridgeConfigReceiver | Sva komunikacija sa PC-om |
| `sys` | NightController, PixelShifter, IdleWatcher, BatteryMonitor, ConnectivityMonitor | Sistemske funkcije |
| `data` | Prefs, FocusTimer, DailyNote | Stanje i podešavanja |

---

## 5. Kako je UI napravljen

### 5.1 UI u kodu, bez XML layout-a
Svaki ekran je `LinearLayout`/`FrameLayout` koji se gradi u konstruktoru. Pomoćna klasa `Ui` ima kratke
fabrike (`text`, `row`, `col`, `lp`, `lpw`, `card`, `pill`), pa su ekrani čitljivi, a nema troška parsiranja XML-a.

### 5.2 Skaliranje „dizajn jedinica"
Sve dimenzije su u dizajn jedinicama: **1024×720 horizontalno**, odnosno **720×1024 uspravno**.
`Ui.s(v)` ih pretvara u piksele faktorom `S`, pa isti kod radi na bilo kojoj rezoluciji.
Od v0.5.1 `S` se računa iz **stvarne veličine korena prikaza**, a ne iz `Display.getSize()`, jer ovaj tablet
uspravno prijavljuje punu visinu (zajedno sa sistemskom trakom).

### 5.3 Rotacija (v0.5)
- Manifest: `screenOrientation="user"`, a aktivnost sama obrađuje `orientation|screenSize`, **bez restarta**.
- `onConfigurationChanged` → `Ui.init` → `buildUi()` ponovo gradi prikaze. Podaci ostaju u keševima
  (`PcBridge`, `TabAudio`, `FocusTimer`) i odmah se ponovo upisuju.
- `Ui.flip(row)` je jedna generička metoda: uspravno pretvara svaki red sa dve kolone u kolonu
  (deca sa težinom dobijaju punu širinu, a levi razmak postaje gornji). Horizontalno ne radi ništa.

### 5.4 Font
**Manrope** (4 debljine), smanjen samo na latinicu i Latin Extended-A (č, ć, š, ž, đ). Cifre su prepravljene
u fiksnu širinu da sat ne „skače". Simboli koji fale u fontu (○●✓☀♪) zamenjeni su znakovima koji postoje (•, –, ↑, ↓).

### 5.5 Izgled „Rustic Glass" (v0.5)
Inspiracija: **macOS Tahoe / Apple Liquid Glass**, prilagođeno uređaju iz 2012:
- **Pozadina od oraha sa sivim podtonom** se **generiše kodom** (`BackgroundView.makeWood`): 8 horizontalnih dasaka,
  talasasta žila iz sinusne tabele (LUT), duge pruge, sitan šum (xorshift), fuge i po jedan sastav po dasci.
  Pravi se **jednom**, u rezoluciji 256×384 `RGB_565` (~196 KB), i deli se između rotacija.
  Na ekran se razvlači filtriranjem, jer je žila mekana pa veća rezolucija ne treba.
- **Svetlo po dobu dana:** radijalni sjaj gore levo (toplo jutro, neutralno podne, ćilibar uveče) + vinjeta.
  Shaderi se prave jednom u minutu, ne pri svakom crtanju.
- **Staklene kartice:** `GradientDrawable` sa 3 boje (svetao gornji odsjaj → dimljena sredina → tamnije dno),
  svetla ivica od 1 px i radijus 24. **Pravo zamućenje (blur) namerno nije korišćeno**: na Mali-400 bi
  koštalo previše GPU vremena i RAM-a, a efekat stakla daju slojevi providnosti.
- **Dugmad su kapsule** (radijus veći od pola visine; Skia ga sama ograniči).
- **Noć:** tamni orah, ćilibar tekst, posebna noćna paleta.

### 5.6 Sopstveni prikazi (Canvas)
- **IconView:** 33 ikonice nacrtane kodom na mreži 24×24. Putanje se grade u pikselima u `onSizeChanged`,
  bez `canvas.scale` (HWUI 4.1 tada mutno crta). Nema PNG ikonica.
- **WeatherChartView:** grafik temperature za 24 h sa glatkom krivom (Catmull-Rom → Bezier `cubicTo`) i stubićima
  padavina. Prst „klizi" po grafiku, a natpisi su unapred izračunati.
- **RingView:** FOKUS tajmer se podešava povlačenjem po prstenu (5–90 min).
- **SwipeRow:** prevlačenje zadataka i mejlova sa `VelocityTracker` + `ObjectAnimator` i „Poništi" od 5 s.
- **TightText:** veliki brojevi (sat, temperatura) bez dodatnog razmaka fonta.

### 5.7 Pravilo „nula alokacija u onDraw"
Svi `Paint`, `Path`, `Rect` i stringovi se prave unapred. `onDraw` samo crta. Tako garbage collector ne prekida
animacije na slabom procesoru.

---

## 6. Funkcije i kako rade

| Funkcija | Metoda |
|---|---|
| **Pronalaženje PC-a** | Tablet šalje UDP broadcast na port 47016, a BentoBridge odgovara svojom adresom. Prva veza ~10 s. |
| **Status sa PC-a** | HTTP GET svake 2 s na `HandlerThread`-u (ne na UI niti). Rezultat je nepromenljiv objekat `Status`. |
| **Šta svira na PC-u** | Windows **SMTC** preko `pywinrt` (Spotify, YouTube u Chrome-u…), sa pomeranjem pozicije (seek). |
| **Jačina zvuka PC-a** | Windows **Core Audio** preko `comtypes` + `pycaw` interfejsa (bez teškog `pycaw.utils`). |
| **PC muzika** | Windows **MCI** (`winmm`): pušta fajlove iz `music_dir` bez ffmpeg-a. |
| **Mini PC Deck** | Zaključaj / ugasi ekran / sleep (uz potvrdu od 4 s) / mute + CPU i RAM preko `ctypes` (`GetSystemTimes`, `GlobalMemoryStatusEx`), bez `psutil`-a. |
| **Vreme** | Open-Meteo (Beograd 44.8040, 20.4651). Ide preko PC-a, a ako PC nije dostupan > 30 min, tablet ga zove sam (HTTP, pa TLS 1.1/1.2 rezerva). Uvek iz keša, uz oznaku „pre X min". |
| **Saveti** | `WeatherAdvice` iz prognoze pravi rečenice na srpskom („Kiša za ~2 h — ponesi jaknu"). |
| **Obsidian** | PC čita i piše vault: `daily/YYYY-MM-DD.md`, brze beleške u `inbox/`, zadaci `[ ]/[x]`, fokus log `- [f] 25m — zadatak`, „Sledeće:" za kalendar. Upis je **atomski** (privremeni fajl + preimenovanje), pa se vault ne može oštetiti. |
| **Outbox (UUID)** | Svaka izmena sa tableta (štikliranje zadatka, brza beleška, fokus) dobija UUID i čeka u redu dok PC nije dostupan. PC pamti primenjene UUID-ove (`applied_ops.json`), pa se ništa ne upiše dvaput. |
| **Gmail** | IMAP sa app-lozinkom: UID, `BODY.PEEK` (ne označava kao pročitano), poslednjih 10–15 nepročitanih. Označavanje kao pročitano je isključeno po difoltu. |
| **TAB zvuk** | `MediaPlayer` za lokalne fajlove (`/sdcard/Music/Bento`) i HTTP radio. `WifiLock` i `PARTIAL_WAKE_LOCK` su aktivni **samo dok svira**. |
| **Radio (v0.5)** | 32 stanice, domaće prve. Svaka ima glavni i rezervni URL. Priprema ima rok od 15 s; ako nijedan URL ne radi, stanica se prigušeno označi i `next()` je preskače. |
| **Ambijent** | `AmbientSynth`: sintetizovana kiša, braon šum i vetar preko `AudioTrack`-a (22 050 Hz, xorshift šum), bez audio fajlova. |
| **Sleep tajmer** | 15/30/60 min sa postepenim utišavanjem. |
| **Auto noćni režim** | `Sensor.TYPE_LIGHT` sa histerezom (tamno < 6 lx 20 s, svetlo > 25 lx 15 s, pauza 120 s) ili po zalasku sunca. Noćni sat je topli ćilibar sa pomeranjem piksela. |
| **Zaštita ekrana** | `PixelShifter` pomera sadržaj po malo; `IdleWatcher` vraća na HUB posle 90 s. |
| **Jutarnji brifing** | Kartica 06–11 h: vreme, zadaci, prvi događaj. |

### 6.1 Dve varijante bez Gradle-a (nobt / bt)
- `src/` je zajednički kod. `src-nobt/` i `src-bt/` sadrže po jednu implementaciju interfejsa `AudioDeviceHook`.
- `nobt` (za CMX Aquila) nema Bluetooth dozvolu ni BT UI. `bt` ima klasični A2DP: `getProfileProxy`,
  ACL/A2DP prijemnike, oznaku „BT: SPOJEN" i automatski nastavak/pauzu.
- `build.sh` za svaku varijantu u manifest ubacuje ili izostavlja dozvolu i generiše `BuildConfig` (`HAS_BLUETOOTH`, `FLAVOR`, `VERSION`).

---

## 7. Build: kako se pravi APK bez Gradle-a

Gradle i Maven Central nisu bili dostupni u radnom okruženju, a i bili bi preteški za ovako mali projekat.
Zato je napravljen **ručni lanac alata** (Debian paketi Android SDK-a):

```
aapt (resursi + R.java)
  → javac (Java 7 sintaksa, bootclasspath = android.jar)
    → api16_audit.py (javap provera)
      → dalvik-exchange / dx (classes.dex)
        → zipalign
          → apksigner (potpis v1 + v2)
```

- **Provera API 16** (`tools/api16_audit.py`): pošto nije bilo `android.jar`-a za API 16, `javap -c -p`
  izlista **svaki** poziv iz kompajliranih klasa, a skripta ga poredi sa listom zabranjenih
  (`setElevation`, `generateViewId`, `java/time`, `Objects`, `Base64`, `AudioAttributes`, BLE, float `drawRoundRect`,
  `clipPath`, `BlurMaskFilter`…). **Build pada** ako nađe i jedan. Poslednji rezultat: 521 (nobt) i 528 (bt) referenci, 0 zabranjenih.
- **Potpisivanje:** ključ za potpisivanje se **nikad** ne stavlja u git (`*.jks` je u `.gitignore`).

---

## 8. Kako je testirano


2. korisnik dvoklikne skriptu (`Faza5_Test.bat`). Ona sama:
   - instalira i pokrene BentoBridge (u `%LOCALAPPDATA%\BentoBridge`, sa autostartom),
   - poveže ADB preko USB-a ili Wi-Fi-ja (`adb tcpip 5555`),
   - testira sve radio stanice sa PC-a (`curl` sa Android User-Agent-om),
   - instalira APK, otvara svaki ekran preko `am start` + intent parametara (`screen`, `night`, `tabplay`…),
   - snima ekrane (`screencap`) horizontalno **i uspravno** (rotacija preko `content insert … user_rotation`),
   - pušta domaće stanice na samom tabletu i iz logcat-a čita „radio ok / radio dead",
   - skuplja `meminfo`, `gfxinfo`, `top`, logcat i log bridge-a,
   - na kraju vraća rotaciju tableta kako je bila.

**Pravila za .bat fajlove** (naučena na greškama): CRLF kraj reda, **bez `|` pipe-a** (rušio je prozor na
Lukinom Windows-u), prozor ostaje otvoren (`cmd /k`), pozadinski procesi se pokreću preko PowerShell
`Start-Process` (da ne zaključaju log fajlove), IP adresa se proverava pre upotrebe.

---

## 9. Optimizacija RAM-a i CPU-a

| Mera | Ušteda / efekat |
|---|---|
| Bez biblioteka (AndroidX, OkHttp…) | APK 234 KB, brže pokretanje (~1,2 s) |
| UI u kodu, bez XML layout-a | Manje inflacije i objekata |
| Nula alokacija u `onDraw` | Bez GC pauza tokom animacija |
| Ikonice i drvo crtani kodom | Nema PNG resursa; drvo ~196 KB u `RGB_565` |
| Nema blur-a | Bez skupih GPU prolaza na Mali-400 |
| Lock-ovi samo dok svira | Baterija i Wi-Fi miruju kad nema zvuka |
| Status na pozadinskoj niti, nepromenljivi objekti | UI nit uvek slobodna |
| **BentoBridge:** lenjo učitavanje (`ssl`, `imaplib`, `email`, `urllib`, `webbrowser`) | Teški moduli se učitavaju tek kad zatrebaju |
| **BentoBridge v0.5.1:** vreme preko običnog HTTP-a i sirovog socket-a | `ssl` se ne učitava za vreme → ~5 MB manje |
| Bez `psutil`-a, CPU/RAM preko `ctypes` | Manji RAM i brža instalacija |
| Jedna instanca (provera socket-a) | Nema duplih procesa |

Izmereno: **tablet ~11,4 MB PSS**, CPU ~10 % dok svira radio. **Bridge** ~19 MB na startu; posle
preuzimanja vremena bio je ~24 MB, a ispravka iz v0.5.1 čeka potvrdu u sledećem testu.

---

## 10. Bezbednost i privatnost

- BentoBridge prihvata zahteve **samo sa privatnih LAN adresa** i samo komande sa dozvoljene liste.
- `/api/admin/quit` radi samo sa `127.0.0.1` (sa samog PC-a).
- Puštanje muzike je ograničeno na `music_dir`, uz proveru protiv „path traversal" (`..\`).
- Gmail app-lozinku upisuje **sam korisnik** u `bridge/config.json`. Fajl nije u git-u i lozinka se nikad ne loguje.
- Debloat tableta je **samo spisak**; ništa se ne gasi bez izričite potvrde.

---

## 11. Način rada (proces)

2. **Spec → kod → build → audit → test na uređaju → ispravke → push.** Isti krug za svaku verziju.
3. **Posle svakog zadatka:** commit i push na GitHub, uz ažuriran README (opis, metrike, plan, dnevnik promena).
4. **`developer.md`** čuva pravila za developer (API 16, .bat pravila, bezbednost), pa svaka nova sesija radi isto.
5. **Odluke na osnovu merenja:** npr. Bluetooth je izbačen tek kad je `pm list features` potvrdio da ga nema,
   a radio stanice ostaju samo ako prođu test sa PC-a i tableta.

---

## 12. Istorija verzija

| Verzija | Šta je doneto |
|---|---|
| 0.1.x | Faza 1: Bento UI, FOKUS, podešavanja, sistemske funkcije, prikaz preko lock screen-a |
| 0.2.x | Tablet nema BT → AUDIO tab postaje daljinski za PC; BentoBridge (Python); potvrđeno na uređaju |
| 0.3.0 | Live vreme, Obsidian (beleška, brze beleške, zadaci, „Sledeće:"), Gmail, autostart |
| 0.4.0 | Faze 2–4: nobt/bt, direktno vreme, 24 h grafik, auto noć, TAB zvuk, Mini PC Deck, swipe kartice, FOKUS log, brifing; **test prošao** |
| 0.5.0 | Rustic Glass izgled, rotacija, 35 radio stanica sa rezervnim URL-ovima; rotacija **potvrđena na uređaju** |
| 0.5.1 | Stvarna visina uspravno, dimljeno staklo, 32 stanice, bridge vreme bez `ssl`-a |

---

## 13. Šta je otvoreno

- Potvrditi v0.5.1 testom (`Faza5_Test.bat`): donja traka uspravno, radio na tabletu, RAM bridge-a.
- **Obsidian vault nije pronađen** na `D:\Notes\Notes`; treba tačna putanja.
- Gmail app-lozinka (korisnik je upisuje sam).
- Debloat tableta, samo uz potvrdu.
