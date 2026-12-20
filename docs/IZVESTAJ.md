# Bento Hub 16 — izveštaj

*Stanje: 20. decembar 2026, 23:45 · verzija **v0.3.0** · repo: https://github.com/lukanikolic-git/bento-hub-16*

## 1. Rezime
| Deo | Stanje |
|---|---|
| **Faza 1** — UI, sistemske funkcije, PC audio daljinski | ✅ **završena i proverena na tabletu** |
| **Faza 2** — live vreme, autostart bridge-a, Obsidian, Gmail | 🟡 **napisana, buildovana i na GitHub-u — čeka test na uređaju i PC-u** |
| Faza 2, stavka 5 (senzor svetla, ADB preko Wi-Fi-ja, debloat) | ⏸ nije odobrena |

Aplikacija radi na CMX Aquila 080-0508 (Android 4.1.1, API 16) sa **~9,8 MB RAM-a** (Java heap ~7 MB), bez grešaka.
Pošto tablet **nema Bluetooth**, muzika svira sa PC-a, a tablet je daljinski preko servisa **BentoBridge**.

## 2. Hardver i okruženje (izmereno)
| Stavka | Vrednost |
|---|---|
| Tablet | Amlogic Meson6, 2× Cortex-A9, Mali-400, 428 MB RAM, heap limit 48 MB, 1024×720 za aplikaciju @ 160 dpi |
| Senzori | akcelerometar, kompas, senzor svetla |
| Bluetooth | **ne postoji** |
| Mreža | Wi-Fi AirTies, tablet <lan-ip>, PC `PC-5` <lan-ip> |
| PC | Windows, ADB ✔, Java 21, Python 3.12 (venv za bridge) + 3.14, Gradle 8.13/9.3.1, nema ffmpeg-a |

## 3. Faza 1 — završeno ✅
- **Build bez Gradle-a** (aapt → javac Java 7 → dx → zipalign → apksigner v1+v2), APK ~190 KB; svaki build proveren `javap` listom — **nijedan poziv iznad API 16**.
- **Modern Bento UI**: tamna pozadina po dobu dana (preračun 1× u minutu), zaobljene kartice, font Manrope (srpska latinica), proceduralne ikonice (sada 33), bez Holo izgleda.
- **Ekrani**: HUB 2×2, AUDIO, FOKUS (15/25/50 min), BELEŠKE, Podešavanja; gornja traka sa bedževima; stalna donja audio traka.
- **Sistem**: ekran uvek uključen, prikaz preko lock screen-a, pixel-shift 1–2 px / 3 min, upozorenje baterija > 40 °C, auto-povratak u HUB posle 90 s (ne tokom FOKUS-a), noćni režim, opcioni kiosk (HOME).
- **PC audio daljinski** (BentoBridge): tablet sam nađe PC za ~10 s, prikazuje „Sada svira“ (proveren uživo sa YouTube-om u Chrome-u), jačina, mute, Spotify / YouTube / lokalna plejlista.
- **Testovi na uređaju**: svi ekrani dan/noć ✔, auto-povratak 90 s ✔, „Sada svira“ ✔, 0 grešaka ✔, RAM 9,8 MB ✔.
  ⏳ Ručno još nisu probane kontrole na dodir (play/pauza, jačina).

## 4. Faza 2 — napisano, čeka test 🟡
| # | Stavka | Šta je urađeno |
|---|---|---|
| 1 | **Live vreme za Beograd** | Bridge preuzima Open-Meteo na 10 min (HTTPS na PC-u); HUB: temperatura, opis, min/max, osećaj, vlaga, vetar, izlazak/zalazak, ikonica po vremenu (sunce, mesec, oblak, kiša, sneg, magla, oluja), oznaka starosti podatka; keš na tabletu kad je PC ugašen |
| 2 | **Autostart BentoBridge-a** | `BentoBridge_Autostart_UKLJUCI.bat` (prečica u Startup, `pythonw` bez prozora), `…_ISKLJUCI.bat`, `BentoBridge_Zaustavi.bat`; uvek radi samo jedna kopija |
| 3 | **Obsidian** | Čita `daily/YYYY-MM-DD.md` iz `D:\Notes\Notes`; BELEŠKE tab prikazuje celu belešku; **brza beleška** sa tableta ide u `inbox/YYYY-MM-DD-tablet.md` (sa frontmatter-om), a dok je PC ugašen čeka u redu na tabletu |
| 4 | **„Sledeće:“, Gmail, zadaci** | „Sledeće:“ = najbliži neurađen zadatak sa vremenom (`- [ ] 14:00 …`); zadaci danas = `- [ ]`/`- [x]` iz dnevne beleške + inbox-a; Gmail preko IMAP-a (samo čitanje): broj nepročitanih + najnoviji naslov, osvežavanje na 3 min |
| — | **RAM budžet bridge-a** | Cilj ≤ 20 MB, maksimum 50 MB. Merenje ugrađeno (log + `/api/status`). Jačina zvuka prebačena na direktan Core Audio (bez `psutil`, ~5 MB manje). **Prava vrednost na Windowsu još nije izmerena.** |

**Bezbednost:** Gmail app-lozinka stoji samo u `bridge/config.json` na tvom PC-u (nije u git-u); bridge prima samo zahteve iz kućne mreže i samo komande sa liste; gašenje samo sa samog PC-a.

## 5. Šta preostaje (kad ti odgovara)
| # | Korak | Ko | Vreme |
|---|---|---|---|
| 1 | Zatvori stari prozor BentoBridge, pokreni `BentoBridge_Autostart_UKLJUCI.bat` | ti (2 klika) | ~1 min |
| 2 | Pokreni `Test.bat` → ja proverim ekrane, vreme, Obsidian, **RAM bridge-a** | ti klik, ja analiza | ~2 min |
| 3 | Gmail: app-lozinka (myaccount.google.com/apppasswords, zahteva 2-step) u `bridge\config.json`, restart bridge-a | ti | ~3 min |
| 4 | Ako bridge pređe 20 MB: optimizacija (lenji import mejla/SSL-a, manje niti) | ja | ~20 min |
| 5 | Probaj rukom: play/pauza/jačina sa tableta + jedna brza beleška | ti | ~1 min |

## 6. Ideje za kasnije (nisu odobrene)
- Auto noćni režim po **senzoru svetla** (tablet ga ima).
- **ADB preko Wi-Fi-ja** — test i instalacija bez USB kabla.
- **Debloat tableta** (Facebook, Twitter troše RAM u pozadini).
- Prebaciti BentoBridge iz `Downloads` u stalnu lokaciju (da ga čišćenje Downloads-a ne obriše).

## 7. Fajlovi
| Gde | Šta |
|---|---|
| `Downloads\BentoHub16\` | APK, `.bat` skripte, `bridge\` (Python), ključ `bento-signing.jks` (**čuvaj — nije u repou**), ovaj izveštaj |
| GitHub `lukanikolic-git/bento-hub-16` | ceo kod, README (uvek ažuran), `developer.md` (pravila za ), `docs/IZVESTAJ.md` |
