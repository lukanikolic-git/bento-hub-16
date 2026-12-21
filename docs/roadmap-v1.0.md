# Bento Hub 16 — plan do v1.0

*Stanje: 21. decembar 2026. · v0.9.0 u radu · korisnik potvrđuje svaki korak sa „DA".*

## Cilj v1.0
Stabilan, dokumentovan proizvod: tablet radi danima bez restarta, budilnik je pouzdan, instalacija ide po
uputstvu bez pomoći, a repo je uredan (jasan README, CHANGELOG, licenca, izdanje sa APK-om).

## v0.9.0 — UI polish + zamrzavanje funkcija
- [x] Predlozi iz runde 3: log dodira „Ugasi/Odloži", uspravno niži grafikon i naslov u doku u 2 reda,
      čuvar ekrana 24/24, traka napretka samo kad svira.
- [x] UI dizajn pregled — prepreke za izdanje: skrol traka ne prekriva sadržaj, uspravni HUB (prognoza ≥ pola,
      Gmail red skriven dok nije povezan), bez uputstava/žargona u tekstu (README, config.json, „prevuci", „tapni").
- [x] Brze stavke: mirna gornja traka (boja samo za izuzetak), temperatura 72 (sat vodi 2:1), izabrano trajanje
      FOKUS-a punom akcent bojom, uspravno dok bez oznake izvora.
- [ ] v0.9.x (srednje): jedinstvena dugmad `Ui.button(PRIMARY/TONAL/TEXT)` 44 px (danas 3 pomoćne funkcije, 31–44 px),
      segmentni izbor (PC/TAB, Muzika/Radio, Kiša/Braon šum), prazna stanja sa ikonicom i dugmetom, red „Danas" 56 px,
      FOKUS „Start" na dnu kartice, Beleške „Sačuvaj" ispod polja.
- [x] v0.9.1: noćni režim podrazumevano Auto (senzor → „Auto: svetlo" + svetlina po senzoru; bez senzora → „Auto: zalazak"), pregled dana se sam zatvara posle 60 s, MIT licenca.
- [ ] **Zamrzavanje funkcija:** posle v0.9.0 samo ispravke grešaka, tekstovi i dokumentacija.

## v0.9.1 — Stvarna upotreba (testovi koji traju)
- [ ] **Dugi test (24 h):** `scripts/windows/dev/test-long.bat` beleži memoriju i CPU svakih 30 min; cilj: PSS < 30 MB, bez rasta.
- [ ] **Pravi budilnik:** jutarnje buđenje zakazano iz Podešavanja (ton i radio), uključujući Odloži.
- [ ] **Gmail + Kalendar:** korisnik upisuje app-lozinku i ICS link u `config.json` na PC-u; proveravamo HUB/Zadatke.
- [ ] Bridge: RAM ≤ 30 MB tokom 24 h; internet saobraćaj po danu (log „internet danas").

## v0.9.2 — Dokumentacija za korisnika
- [ ] README za v1.0: šta je, slike ekrana (izbor iz `out6` u `docs/images/`), instalacija tablet + PC korak po korak,
      teme, budilnik, rešavanje problema, FAQ (srpski + kratak engleski rezime).
- [ ] `CHANGELOG.md` (istorija izdvojena iz README-a; README ostaje kratak).
- [ ] Specifikacije (SR/EN) → verzija dokumenta 2.0, stanje v1.0.
- [ ] Licence trećih strana: fontovi (OFL, već u `android/assets/fonts`), radio = samo linkovi.

## v0.9.3 — Sređivanje git-a
- [x] `bridge/applied_ops.json` (stanje bridge-a u radu) skinut iz praćenja i dodat u `.gitignore`.
- [x] Standardna struktura (v0.9.2): `android/` (src/main|nobt|bt), `scripts/windows/` (+ `dev/`), `docs/` (kebab-case),
      `CHANGELOG.md`, `.gitattributes` (CRLF za .bat); stare test skripte (Faza1/4/Test) uklonjene (ostaju u istoriji gita).
- [x] Skripte za korisnike bez tvrdo upisane IP adrese; nova `install-app.bat`.
- [ ] Obrisati lokalnu oznaku `pre-v0.6.0-v0.5.1` (postoji samo lokalno).
- [ ] Opis i teme repoa na GitHub-u (javna izmena — tek posle „DA").
- [ ] Istorija se NE prepisuje (nema potrebe; identitet je već ispravan u svim commit-ima).

## v1.0.0 — Izdanje
- [ ] versionName 1.0.0, potpisani APK-ovi `nobt` i `bt`, ZIP BentoBridge-a, SHA-256 kontrolne sume.
- [ ] Anotirana oznaka `v1.0.0` + GitHub Release sa APK-om i beleškama (javno — tek posle „DA").
- [ ] Ključ za potpisivanje ostaje isti (`bento-signing.jks`, nikad u repo) — isti potpis = nadogradnja bez brisanja.

## Odluke korisnik (donete 21. 12. 2026)
1. **Licenca: MIT** — `LICENSE` u korenu (fontovi zadržavaju OFL 1.1, radio su samo linkovi).
2. **Izdanje sadrži oba APK-a:** `nobt` (CMX Aquila i tableti bez Bluetooth-a) i `bt`.
3. **Noćni režim podrazumevano automatski** (sa senzorom svetla: po svetlu u sobi + svetlina po senzoru;
   bez senzora: po zalasku sunca); pregled dana sam nestaje posle 60 s. (v0.9.1)
4. **Provera pravopisa** ostaje uključena (curenje memorije rešeno drugačije).
