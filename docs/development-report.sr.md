# Bento Hub 16: izveštaj o stanju

*Stanje: 21. decembar 2026. · verzija **v0.9.2** · repo: https://github.com/lukanikolic-git/bento-hub-16*
*Tehnički detalji: [specifikacija (srpski)](specification/tehnicka-specifikacija.sr.md) · [English](specification/technical-specification.en.md)*

## 1. Rezime
| Deo | Stanje |
|---|---|
| Faza 1: UI, sistemske funkcije, PC audio daljinski | ✅ proveren na tabletu |
| Faze 2–4 (v0.4.0): vreme, Obsidian, Gmail, TAB zvuk, noćni režim, swipe, FOKUS | ✅ test prošao |
| v0.5.0–0.5.2: Rustic Glass, rotacija, 32 radio stanice, baterija u traci | ✅ test prošao |
| v0.5.3: budilnik, dnevna beleška jednim dodirom, Google Kalendar, rokovi, FOKUS nedelja | ✅ test prošao (kalendar čeka tvoj ICS link) |
| **v0.5.4**: plejer na posebnoj niti, ikonice i FOKUS uspravno | 🟡 ide u sledeći test zajedno sa v0.6.0 |
| Faza 6 (v0.6.0): Liquid Glass (Light + Dark + Night Amber, Rustic ostaje) | ✅ test prošao (0 rušenja, 13,6 MB PSS) |
| v0.6.1: Apple boje, Inter / Manrope / JetBrains Mono NFM, čuvar ekrana u stilu teme | ✅ test prošao (14,2 MB PSS; Wi-Fi ADB pukao usred testa) |
| v0.6.2–0.6.3: tabovi sa ikonicama i bojama, čuvar ekrana u Podešavanjima, noć po zalasku sunca, manje interneta | ✅ test prošao (16 MB PSS, 1 % CPU) |
| Pun ekran (sakrivanje Android trake) | ❌ nije moguće: tablet nema root; traka ostaje zatamnjena |
| v0.6.4: tanji klizači, plava ispuna u svetlom izgledu | ✅ u v0.7.0 |
| v0.7.0: Bento Glass (Alabaster + Graphite, 3 nivoa površina, mirna navigacija, preuređena Podešavanja) | ✅ testirano; primedbe: tačkasta pozadina, razmaci, drvo |
| v0.7.1: glatka 32-bitna pozadina, jedna skala razmaka (16/20), Mocha umesto drveta | ✅ testirano (17 MB, 2 % CPU, 0 padova) |
| v0.8.0: Tokyo Night + budilnik sa 4 ugrađena tona | ✅ testirano; ton se nije čuo (STREAM_ALARM), Tokyo 11 % CPU |
| v0.8.1: budilnik na STREAM_MUSIC + ekran budilnika, UI runda 1 | ✅ testirano (ton 15/15, Tokyo 8 % CPU, 0 padova) |
| v0.8.2: UI runda 2 + optimizacija | ✅ testirano (Views 1706 → 1283, heap 8,5 MB, 0 padova) |
| **v0.9.0**: runda 3 + UI dizajn pregled (prepreke za izdanje), plan za v1.0 | 🟡 čeka `test-tablet.bat` |
| **v0.9.1**: MIT licenca, noćni režim Auto (+ svetlina po senzoru), pregled dana se sam zatvara | 🟡 čeka `test-tablet.bat` |

## 2. Izmereno (v0.5.2, tablet CMX Aquila)
| Stavka | Vrednost |
|---|---|
| RAM aplikacije | 12,8 MB PSS, 8 % CPU (cilj < 30 MB, heap ≤ 25 MB) |
| CPU | ~3 % u miru, ~10 % dok svira radio |
| Rotacija | uspravno 768×976, horizontalno 1024×720; bez rušenja |
| Obsidian | vault povezan (`D:\Notes\Notes`) |
| Radio | 56/56 adresa odgovara sa PC-a; 7 stanica potvrđeno na tabletu; Banker, Karolina, TDI, Play, Hit FM, Cool, Super FM: Amlogic plejer spor, ispravka u v0.5.4 |
| BentoBridge RAM | 20,5 MB na startu, 23,4 MB u radu (cilj ≤ 30 MB, max 50) ✅ |

## 3. Novo u v0.5.3
| Funkcija | Kako radi |
|---|---|
| **Radio budilnik** | Podešavanja → Budilnik: vreme (–/+ 15 min), izvor (tap: stanica → … → Kiša, pa pon–pet / svaki dan), prekidač. Pali ekran, pojačava 8 % → 100 % za 2 min, sam se gasi posle 60 min. Ako stanica ne radi, pušta kišu. Preživljava restart tableta. |
| **Dnevna beleška jednim dodirom** | BELEŠKE → „+ Napravi današnju" kad beleška ne postoji. Bridge koristi šablon iz `.obsidian/daily-notes.json` ili `templates/*daily*`, inače podrazumevani. Postojeću belešku nikad ne menja. |
| **Google Kalendar** | U `config.json` upiši `calendar_ics` (Google Kalendar → Podešavanja kalendara → „Tajna adresa u iCal formatu"). „Sledeće:" bira najraniji od kalendara i današnjih zadataka sa vremenom. Osvežava se na 15 min. |
| **Rokovi** | ZADACI → sekcija ROKOVI: otvoreni zadaci sa datumom iz celog vault-a (`📅 2026-12-24`, `due:: …`, `rok: …`), 60 dana unazad do 45 dana unapred; „kasni / danas / sutra" u boji. |
| **FOKUS statistika** | FOKUS → stubići za 7 dana + zbir (iz `- [f] 25m …` u dnevnim beleškama). |
| Ispravke | Trouglovi na dugmadima uspravno (HWUI 4.1 keš putanja), zupčanik uspravno, radio log se čuva odmah posle provere. |

## 4. Šta ti treba da uradiš
| # | Korak | Vreme |
|---|---|---|
| 1 | Dvoklik `test-radio-alarm.bat` (instalira v0.5.3 + novi bridge, testira sve) | ~10 min |
| 2 | Google Kalendar: tajni iCal link u `%LOCALAPPDATA%\BentoBridge\config.json` → `calendar_ics`, pa restart bridge-a | ~3 min |
| 3 | Gmail app-lozinka u isti `config.json` (kad budeš hteo) | ~3 min |
| 4 | Uključi budilnik u Podešavanjima i probaj ga za 2–3 minuta | ~5 min |

## 5. Faza 6: Liquid Glass (v0.6.0)
| Deo | Kako |
|---|---|
| Pozadina | Fluid sa 5 orbova (opadanje 1 − d²/r², bez sqrt), 256×192 RGB_565 + Bayer 4×4; boje po dobu dana i vremenu (keš, bez novih poziva mreže) |
| Staklo | Frost 64×64 (2× box blur + vibrancy 1,32) kroz `BitmapShader` sa lupom 1,08×; telo + meniskus u jednom gradijentu; rub 1 px; senka i kosina samo na glavnim karticama i trakama |
| Trake | Plutajuće kapsule u istoj visini kao v0.5; bela „kap" ispod aktivnog taba (tamno mastilo), animacija 240 ms |
| Kontrole | Klizači kao u Control Center-u (kapsule), prekidači i plej u sistemskoj plavoj, sat u Manrope SemiBold |
| Izbor | Podešavanja → Tema (Liquid / Rustic) i Izgled (Auto / Svetli / Tamni); Auto: dan svetlo, noć tamno, spavanje (22–06) ćilibar |
| Bezbednost podataka | `install -r`, isti ključ, stari ključevi u prefs netaknuti; novi: `theme`, `appearance`, `night_amber_clock` |

## 6. Čuvar ekrana (screensaver): kako radi
1. Kad tablet 90 s niko ne dira, aplikacija se sama vrati na HUB.
2. Podešavanja → **Čuvar ekrana** (levo, ispod Noćnog režima): tap na „Noću" menja Noću → Uvek → Isključen; „Pokaži" ga odmah prikazuje. „Noću" = posle zalaska / pre izlaska sunca (iz prognoze; bez nje 21–07) ili kad je ručni noćni režim uključen. Tablet **nema senzor svetla**, pa „Auto: svetlo" ne postoji; za automatsku noćnu temu izaberi Noćni režim → „Auto: zalazak".
3. Noću je sat uvek ćilibarni na crnom (ekran 8 % svetline, bez plave i bele svetlosti). Danju je u stilu teme: Liquid fluid pozadina + staklena kapsula sa vremenom i „Sledeće", Rustic drvo; svetlina 35 %.
4. Sadržaj se pomera par piksela svakog minuta (zaštita ekrana). Dodir bilo gde ga gasi.

## 7. Internet saobraćaj (PC preko Wi-Fi-ja)
| Šta | Koliko često | Procena po danu |
|---|---|---|
| Vreme (Open-Meteo, običan HTTP) | 20 min | ~0,4 MB |
| Gmail (IMAP, ako je podešen) | 10 min | ~1–3 MB |
| Google Kalendar (ICS, gzip + 304) | 30 min | ~0,1–2 MB (0 kad se ne menja) |
| Tablet ↔ PC (status, komande) | 2 s | samo kućna mreža, ne ide na internet |
| Radio na tabletu | dok svira | ~58 MB po satu (128 kbps), troši ruter, ne laptop |

`bridge.log` na svakih 10 min upisuje „internet danas X KB" (vreme + kalendar).

## 8. Bezbednost
`config.json` (Gmail lozinka, kalendar link) je samo na tvom PC-u, nije u git-u i ne loguje se. Bridge prima samo zahteve iz kućne mreže. Ključ za potpisivanje se ne menja, pa `adb install -r` čuva podatke aplikacije.
