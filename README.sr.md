# Bento Hub 16

[English](README.md)

Bento Hub 16 pretvara stari Android tablet u kontrolnu tablu za zid ili sto koja je stalno uključena.
Prikazuje veliki sat, vremensku prognozu, sledeći događaj, današnju belešku i zadatke, nepročitanu poštu i
FOKUS tajmer, a služi i kao radio, budilnik i daljinski upravljač za muziku na računaru. Mali prateći program
za Windows, **BentoBridge**, donosi podatke iz Obsidiana, Gmail-a i Google Kalendara i izvršava komande za
medije preko lokalne mreže. Aplikacija radi na Androidu 4.1 (API 16) i novijim, bez Google Play servisa, i
troši oko 17 MB RAM-a.

Interfejs aplikacije postoji na engleskom i srpskom (`bento-hub-16-en.apk` / `bento-hub-16-sr.apk`; jezik se menja i u Podešavanjima).

## Funkcije

- **Hub** – sat čitljiv sa drugog kraja sobe, datum, prognoza sa grafikonom za 24 sata i savetom, sledeći
  događaj, današnja dnevna beleška, zadaci, nepročitana pošta i FOKUS jednim dodirom.
- **Zadaci** – današnji zadaci i rokovi iz celog vault-a; prevlačenjem se označavaju, uz „Poništi".
  Nepročitana Gmail pošta.
- **Beleške** – današnja Obsidian dnevna beleška (pravi se iz tvog šablona jednim dodirom) i brze beleške.
- **Audio** – daljinski za računar (šta svira, pusti/pauza, premotavanje, jačina, YouTube pretraga, muzička
  biblioteka) i zvuk na tabletu: 30+ domaćih radio stanica sa rezervnim adresama, lokalna muzika, ambijentalni
  zvuci (kiša, braon šum, vetar) i tajmer za spavanje.
- **Fokus** – tajmer od 5 do 90 minuta vezan za trenutni zadatak, sa statistikom za 7 dana.
- **Budilnik** – 4 ugrađena tona, radio ili kiša, postepeno pojačavanje, odlaganje, ponovo se zakazuje posle
  restarta.
- **Jutarnji pregled dana**, **čuvar ekrana** sa pomeranjem piksela i opcioni kiosk režim (početni ekran).
- **Teme** – Bento Glass (svetla i tamna, podrazumevana), Liquid Glass, Mocha i Tokyo Night; tri fonta
  (Inter, Manrope, JetBrains Mono).
- **Automatski noćni režim** – po senzoru svetla gde postoji (uključujući svetlinu ekrana), inače po lokalnom
  zalasku sunca.
- **Radi bez mreže** – svaki ekran se prikazuje iz keša; izmene sa tableta čekaju u redu i šalju se kada se
  računar vrati.
- **Mala potrošnja** – oko 17 MB RAM-a na tabletu, BentoBridge najviše 30 MB na računaru.

## Zahtevi

| Deo | Zahtev |
|---|---|
| Tablet | Android 4.1 (API 16) ili noviji, bilo koja veličina ekrana, horizontalno ili uspravno |
| Računar (opciono) | Windows 10 ili 11, Python 3.12, u istoj lokalnoj mreži kao tablet |
| Instalacija | [Android platform tools](https://developer.android.com/tools/releases/platform-tools) (`adb`) ili ručna instalacija APK-a |

Bez BentoBridge-a tablet i dalje ima sat, prognozu (preuzima je direktno), radio, lokalnu muziku,
ambijentalne zvuke, FOKUS tajmer i budilnik.

## Brzi početak

### Tablet

1. Preuzmi `bento-hub-16-sr.apk` sa [poslednjeg izdanja](../../releases/latest).
2. Uključi USB debugging na tabletu i poveži ga sa računarom.
3. Instaliraj aplikaciju:
   ```
   adb install -r bento-hub-16-sr.apk
   ```
   Na Windows-u umesto toga možeš da pokreneš `scripts\windows\install-app.bat`.

### Prateći program za Windows (BentoBridge)

1. Instaliraj [Python 3.12](https://www.python.org/downloads/windows/) i označi „Add python.exe to PATH".
2. Pokreni `scripts\windows\install-bridge.bat`. Skripta kopira bridge u `%LOCALAPPDATA%\BentoBridge`, pravi
   virtuelno okruženje, uključuje autostart i pokreće bridge.
3. Podesi lokaciju iz komandne linije u folderu `%LOCALAPPDATA%\BentoBridge`, pa ponovo pokreni bridge
   (`stop-bridge.bat`, zatim `autostart-on.bat`):
   ```
   python bento_config.py set-location "Beograd"
   ```
4. Otvori aplikaciju na tabletu. Ona sama pronalazi bridge za oko 10 sekundi.

Za ADB preko Wi-Fi-ja, autostart i rešavanje problema vidi [docs/installation.md](docs/installation.md)
(na engleskom).

## Podešavanje

BentoBridge čita `config.json` pored `bento_bridge.py`. Fajl se pravi iz `config.example.json` pri prvom
pokretanju i nije u kontroli verzija.

| Ključ | Namena |
|---|---|
| `location` | `{ "name", "lat", "lon" }` za prognozu i zalazak sunca |
| `vault_path` | Putanja do Obsidian vault-a |
| `gmail` | `{ "user", "app_password" }` – Gmail [app-lozinka](https://support.google.com/accounts/answer/185833), samo čitanje |
| `calendar_ics` | Privatna iCal (ICS) adresa Google Kalendara |
| `music_dir` | Folder sa muzikom za plejer na računaru i za slanje na tablet |

Svi ključevi su opcioni. Kompletan opis: [docs/configuration.md](docs/configuration.md).

## Build iz izvornog koda

APK se pravi bez Gradle-a, na Linuxu:

```
sudo apt install aapt dalvik-exchange apksigner zipalign android-sdk-platform-23 openjdk-17-jdk-headless
scripts/build-apk.sh
```

Rezultat su `build/bento-hub-16-en.apk` i `build/bento-hub-16-sr.apk`. Svaki build pokreće `scripts/tools/api16-audit.py`, koji obara build na
svaki poziv iznad API 16. Potreban je sopstveni ključ za potpisivanje; build ga nikad ne pravi sam. Detalji su
u [docs/development.md](docs/development.md).

## Struktura repozitorijuma

```
bento-hub-16/
├── src/
│   ├── android/            Android aplikacija (Java 7, API 16, bez Gradle-a)
│   │   ├── AndroidManifest.xml
│   │   ├── src/main/java/  io.github.bentohub.*
│   │   ├── res/
│   │   └── assets/         fontovi, lista radio stanica, tonovi budilnika
│   └── bridge/             BentoBridge, prateći program za Windows (Python)
├── scripts/
│   ├── build-apk.sh        build APK-a
│   ├── tools/              api16-audit.py, gen-alarm-tones.py
│   └── windows/            instalacija, autostart i ADB pomoćne skripte (dev/ sadrži test skripte)
├── docs/                   arhitektura, instalacija, podešavanje, razvoj, plan, specifikacija
├── assets/                 slike za repozitorijum
├── CHANGELOG.md
├── LICENSE
└── README.md
```

## Dokumentacija

- [Arhitektura](docs/architecture.md)
- [Instalacija](docs/installation.md)
- [Podešavanje](docs/configuration.md)
- [Razvoj](docs/development.md)
- [Plan do v1.0](docs/roadmap.md)
- [Tehnička specifikacija](docs/specification.sr.md) ([English](docs/specification.md))
- [Dnevnik promena](CHANGELOG.md)

Dokumentacija u `docs/` je na engleskom, osim tehničke specifikacije koja postoji i na srpskom.

## Licenca

[MIT](LICENSE). Ugrađeni fontovi su pod licencom SIL Open Font License 1.1; napomene o komponentama trećih
strana su u fajlu `LICENSE`.
