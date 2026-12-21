package io.github.bentohub.ui;

/**
 * Palete: Bento Glass (Alabaster / Graphite), Liquid Glass (Light / Dark), Mocha i Night Amber. Sve koriste isti
 * glatki fluid (GlassBackdrop) i staklo; drvo (Rustic, do v0.7.0) je uklonjeno.
 */
public final class Palette {
    public final boolean night;
    public final int text, textDim, textFaint;
    public final int accent, accent2, onAccent;
    public final int cardFill, cardStroke, inner, chip;
    /** Staklo: gornji odsjaj, sredina, dno (vertikalni gradijent kartice). */
    public final int glassTop, glassMid, glassBot;
    /** Drvo: tamna žila, srednji ton, svetla žila, fuga između dasaka. */
    public final int woodDark, woodMid, woodLight, woodSeam;
    public final int warn, ok;
    /** Liquid Glass tokeni (null = Rustic Glass, koji ostaje netaknut). */
    public final Lq lq;
    public final boolean liquid;
    /** Bento Glass (Alabaster / Graphite): manje kartica, ravne površine, bez pilula; koristi isti stakleni motor. */
    public final boolean bento;
    /** Tamni UI (Liquid Dark, Bento Graphite, Night Amber). */
    public final boolean darkUi;
    /** Tokyo Night (v0.8.0): i3/Wayland stil — oštri prozori, razmaci 8, fokus okvir, živa pozadina. */
    public final boolean tiling;

    // Svetlo kroz prozor po satu (sjaj gore levo): jutro toplo, podne neutralno, veče ćilibar, noć skoro ništa.
    private static final int[] KH = {0, 5, 7, 10, 14, 18, 20, 24};
    private static final int[] KG = {0x10A08A70, 0x18B09070, 0x38FFC890, 0x30F2E6D8, 0x2CEDE6DE, 0x3CFFB070, 0x20C08060, 0x10A08A70};
    private static final int[] KV = {0xB0000000, 0xA8000000, 0x80000000, 0x70000000, 0x70000000, 0x88000000, 0xA0000000, 0xB0000000};

    private Palette(boolean night, int text, int textDim, int textFaint, int accent, int accent2, int onAccent,
                    int cardFill, int cardStroke, int inner, int chip, int warn, int ok,
                    int gTop, int gMid, int gBot, int wDark, int wMid, int wLight, int wSeam, Lq lq) {
        this.lq = lq;
        this.liquid = lq != null;
        this.bento = lq != null && lq.mode >= MODE_BENTO_LIGHT;
        this.darkUi = lq != null && lq.mode != MODE_LIGHT && lq.mode != MODE_BENTO_LIGHT;
        this.tiling = lq != null && lq.mode == MODE_TOKYO;
        this.night = night;
        this.text = text;
        this.textDim = textDim;
        this.textFaint = textFaint;
        this.accent = accent;
        this.accent2 = accent2;
        this.onAccent = onAccent;
        this.cardFill = cardFill;
        this.cardStroke = cardStroke;
        this.inner = inner;
        this.chip = chip;
        this.warn = warn;
        this.ok = ok;
        glassTop = gTop;
        glassMid = gMid;
        glassBot = gBot;
        woodDark = wDark;
        woodMid = wMid;
        woodLight = wLight;
        woodSeam = wSeam;
    }

    // ================================================================ Liquid Glass (v0.6.0)
    public static final int MODE_LIGHT = 0, MODE_DARK = 1, MODE_AMBER = 2, MODE_BENTO_LIGHT = 3, MODE_BENTO_DARK = 4, MODE_MOCHA = 5, MODE_TOKYO = 6;

    /** Bento Alabaster: topli kamen i mastilo (svetlo), akcent duboka žalfija, bez plave i ljubičaste. */
    public static Palette bentoAlabaster() {
        Lq q = new Lq(MODE_BENTO_LIGHT,
                new int[]{0xA6FAF8F4, 0x9CF8F5F0, 0x92F6F3EE, 0x88F5F2EC},
                new int[]{0xA6FAF8F4, 0x9CF8F5F0, 0x92F6F3EE, 0x88F5F2EC},
                new int[]{0xB4FBFAF7, 0xA8F9F7F3, 0x9EF7F4EF, 0x96F5F2EC},
                new int[]{0xCCFFFFFF, 0x66FFFFFF, 0x261F1C18, 0x261F1C18},
                new int[]{0x55FFFFFF, 0x00FFFFFF},
                0x141F1C18, 0xFF2D6A4F, 0x00000000, 0xFF1C1B19, 0xFF78716C,
                0x261F1C18, 0xFF2D6A4F, 0xFFFFFFFF, 0xFF2D6A4F, 0x222D6A4F, 0x14201A10);
        return new Palette(false, 0xFF1C1B19, 0xFF57534E, 0xFF6B655F, 0xFF2D6A4F, 0xFF3B7A57, 0xFFFFFFFF,
                0x181F1C18, 0x1F1C1B19, 0x181F1C18, 0x101F1C18, 0xFFB45309, 0xFF2D6A4F,
                q.z1[0], q.z1[1], q.z1[3], 0, 0, 0, 0, q);
    }

    /** Bento Graphite: dimljeni grafit i mesing (tamno), kao Braun/Leica stoni uređaj. */
    public static Palette bentoGraphite(boolean nightCtx) {
        Lq q = new Lq(MODE_BENTO_DARK,
                new int[]{0x8C1E201D, 0x841C1E1B, 0x7C1A1C19, 0x78181A17},
                new int[]{0x8C1E201D, 0x841C1E1B, 0x7C1A1C19, 0x78181A17},
                new int[]{0x9A22241F, 0x90202220, 0x881E201D, 0x841C1E1B},
                new int[]{0x2EFFFFFF, 0x1EFFFFFF, 0x14FFFFFF, 0x12FFFFFF},
                new int[]{0x16FFFFFF, 0x00FFFFFF},
                0x33000000, 0xFFD4A359, 0x00000000, 0xFFF2EFE9, 0xFF78716C,
                0x1FFFFFFF, 0xFFD4A359, 0xFF111210, 0xFFD4A359, 0x22D4A359, 0x40000000);
        return new Palette(nightCtx, 0xFFF2EFE9, 0xFFA8A29E, 0xFF8C857F, 0xFFD4A359, 0xFF6FA68A, 0xFF111210,
                0x12FFFFFF, 0x14FFFFFF, 0x12FFFFFF, 0x0CFFFFFF, 0xFFD97757, 0xFF6FA68A,
                q.z1[0], q.z1[1], q.z1[3], 0, 0, 0, 0, q);
    }

    /** Mocha (v0.7.1, zamenjuje drvo): tamna kafa/kakao, glatki prelaz bez teksture, krem mastilo, bakarni akcenat. */
    public static Palette mocha(boolean nightCtx) {
        Lq q = new Lq(MODE_MOCHA,
                new int[]{0x8C34281F, 0x842F241C, 0x7C2B2119, 0x78271E17},
                new int[]{0x8C34281F, 0x842F241C, 0x7C2B2119, 0x78271E17},
                new int[]{0x9A3A2D23, 0x90352920, 0x88312620, 0x842D231C},
                new int[]{0x30FFE8D0, 0x1CFFE8D0, 0x12FFE8D0, 0x14FFE8D0},
                new int[]{0x16FFE8D0, 0x00FFE8D0},
                0x40000000, 0xFFD08A5C, 0x00000000, 0xFFF3E9DC, 0xFF8C7B6B,
                0x22FFE8D0, 0xFFD08A5C, 0xFF1A120D, 0xFFD08A5C, 0x22D08A5C, 0x48000000);
        return new Palette(nightCtx, 0xFFF3E9DC, 0xFFC2B2A1, 0xFF8C7B6B, 0xFFD08A5C, 0xFF9DB48A, 0xFF1A120D,
                0x12FFE8D0, 0x18FFE8D0, 0x12FFE8D0, 0x0CFFE8D0, 0xFFE07A5F, 0xFF9DB48A,
                q.z1[0], q.z1[1], q.z1[3], 0, 0, 0, 0, q);
    }

    /**
     * Tokyo Night (v0.8.0, folke/tokyonight „night"): bg #1A1B26, fg #C0CAF5, plava #7AA2F7, ljubičasta #BB9AF7,
     * cijan #7DCFFF, zelena #9ECE6A, narandžasta #FF9E64, crvena #F7768E. Prozori kao u i3/Sway (bez stakla).
     */
    public static Palette tokyoNight(boolean nightCtx) {
        Lq q = new Lq(MODE_TOKYO,
                new int[]{0xEB1A1B26, 0xEB1A1B26, 0xEB1A1B26, 0xEB1A1B26},
                new int[]{0xF01A1B26, 0xF01A1B26, 0xF01A1B26, 0xF01A1B26},
                new int[]{0xEB16161E, 0xEB16161E, 0xEB16161E, 0xEB16161E},
                new int[]{0xFF3B4261, 0xFF3B4261, 0xFF3B4261, 0xFF3B4261},
                new int[]{0x00000000, 0x00000000},
                0x00000000, 0xFF7AA2F7, 0x00000000, 0xFFC0CAF5, 0xFF8A92BE,
                0xFF292E42, 0xFF7AA2F7, 0xFF1A1B26, 0xFF7DCFFF, 0x267DCFFF, 0x50000000);
        return new Palette(nightCtx, 0xFFC0CAF5, 0xFFA9B1D6, 0xFF8A92BE, 0xFF7AA2F7, 0xFF9ECE6A, 0xFF1A1B26,
                0xE61A1B26, 0xFF292E42, 0xE61F2335, 0xFF24283B, 0xFFFF9E64, 0xFF9ECE6A,
                q.z1[0], q.z1[1], q.z1[3], 0, 0, 0, 0, q);
    }

    /** Tokeni za Liquid Glass (iPadOS 26 / macOS Tahoe): staklo u 4 prolaza, ivice, trake, slajderi. */
    public static final class Lq {
        public final int mode;
        /** 4 stope tela stakla: Z1 kartica, gusta lista (+mleko), Z2 plutajuća traka. */
        public final int[] z1, dense, z2;
        /** dijagonalni rub (4 stope) i unutrašnja kosina (2 stope). */
        public final int[] rim, bevel;
        public final int shadow, pill, pillShadow, inkActive, inkInactive;
        public final int sliderTrack, sliderFill, sliderIcon, chart, chartWash, vignette;

        Lq(int mode, int[] z1, int[] dense, int[] z2, int[] rim, int[] bevel, int shadow, int pill, int pillShadow,
           int inkActive, int inkInactive, int sliderTrack, int sliderFill, int sliderIcon, int chart, int chartWash,
           int vignette) {
            this.mode = mode;
            this.z1 = z1;
            this.dense = dense;
            this.z2 = z2;
            this.rim = rim;
            this.bevel = bevel;
            this.shadow = shadow;
            this.pill = pill;
            this.pillShadow = pillShadow;
            this.inkActive = inkActive;
            this.inkInactive = inkInactive;
            this.sliderTrack = sliderTrack;
            this.sliderFill = sliderFill;
            this.sliderIcon = sliderIcon;
            this.chart = chart;
            this.chartWash = chartWash;
            this.vignette = vignette;
        }
    }

    /** Liquid Light: tamno mastilo na kristalno belom staklu iznad živog plavog fluida. */
    public static Palette liquidLight() {
        // Apple sistemske boje (svetlo): label #000 ~85 %, secondary #3C3C43 ~60 %, plava #007AFF, zelena #34C759,
        // crvena #FF3B30; staklo je bistrije (manje „mleka"), rub je beli dvostruki odsjaj (bez plavog tona).
        Lq q = new Lq(MODE_LIGHT,
                new int[]{0x7AFFFFFF, 0x4EFFFFFF, 0x46FFFFFF, 0x60FFFFFF},
                new int[]{0xA2FFFFFF, 0x8AFFFFFF, 0x84FFFFFF, 0x96FFFFFF},
                new int[]{0x96FFFFFF, 0x6CFFFFFF, 0x62FFFFFF, 0x80FFFFFF},
                new int[]{0xFFFFFFFF, 0x66FFFFFF, 0x2EFFFFFF, 0xB3FFFFFF},
                new int[]{0x66FFFFFF, 0x00FFFFFF},
                0x1C000000, 0xFFFFFFFF, 0x1A000000, 0xFF1C1C1E, 0xFF3C3C43,
                0x33787880, 0xFF007AFF, 0xFFFFFFFF, 0xFF007AFF, 0x2E007AFF, 0x22001030);
        return new Palette(false, 0xFF1C1C1E, 0xFF4A4A50, 0xFF6C6C72, 0xFF007AFF, 0xFF34C759, 0xFFFFFFFF,
                0x7AFFFFFF, 0x66FFFFFF, 0x1F767680, 0x14747480, 0xFFFF3B30, 0xFF34C759,
                q.z1[0], q.z1[1], q.z1[3], 0, 0, 0, 0, q);
    }

    /** Liquid Dark: belo mastilo na dimljenom škriljac-staklu iznad dubokog kobalt fluida. */
    public static Palette liquidDark(boolean nightCtx) {
        // Apple sistemske boje (tamno): label #FFF, secondary #EBEBF5 ~60 %, plava #0A84FF, zelena #30D158,
        // crvena #FF453A; staklo je neutralno dimljeno sivo (ne plavo), rub beli.
        Lq q = new Lq(MODE_DARK,
                new int[]{0x6E3A3A3E, 0x5A1C1C1E, 0x521C1C1E, 0x6A141416},
                new int[]{0x823A3A3E, 0x701C1C1E, 0x6A1C1C1E, 0x7E141416},
                new int[]{0x7A48484C, 0x6622222A, 0x5E202026, 0x76161618},
                new int[]{0xB3FFFFFF, 0x2EFFFFFF, 0x14FFFFFF, 0x5CFFFFFF},
                new int[]{0x2EFFFFFF, 0x00FFFFFF},
                0x33000000, 0xF2FFFFFF, 0x33000000, 0xFF1C1C1E, 0xEBFFFFFF,
                0x3D767680, 0xF2FFFFFF, 0xFF1C1C1E, 0xFF64D2FF, 0x2E64D2FF, 0x66000000);
        return new Palette(nightCtx, 0xFFFFFFFF, 0xFFAEAEB2, 0xFF8E8E93, 0xFF0A84FF, 0xFF30D158, 0xFFFFFFFF,
                0x5A1C1C1E, 0x2EFFFFFF, 0x2E767680, 0x24767680, 0xFFFF453A, 0xFF30D158,
                q.z1[0], q.z1[1], q.z1[3], 0, 0, 0, 0, q);
    }

    /** Night Amber (spavaća soba): skoro crno + prigušen ćilibar, bez plave i bele. */
    public static Palette nightAmber() {
        Lq q = new Lq(MODE_AMBER,
                new int[]{0xA80D0906, 0xA00B0805, 0x9C0A0705, 0x99090604},
                new int[]{0xB00D0906, 0xA80B0805, 0xA40A0705, 0xA0090604},
                new int[]{0xB00E0A07, 0xA40C0906, 0xA00B0806, 0x9C0A0705},
                new int[]{0x2EF59E0B, 0x06000000, 0x06000000, 0x1CF59E0B},
                new int[]{0x14F59E0B, 0x00F59E0B},
                0x30000000, 0x2CF59E0B, 0x00000000, 0xFFFBBF24, 0xB0B45309,
                0x30000000, 0x66F59E0B, 0xFF120C07, 0xFFF59E0B, 0x22F59E0B, 0x90000000);
        return new Palette(true, 0xFFF59E0B, 0xFFB45309, 0xFF78350F, 0xFFF59E0B, 0xFFB45309, 0xFF120C07,
                0xA80D0906, 0x1CF59E0B, 0x14F59E0B, 0x10F59E0B, 0xFFF97316, 0xFFB45309,
                q.z1[0], q.z1[1], q.z1[3], 0, 0, 0, 0, q);
    }

    /**
     * Izbor palete. theme: "liquid" | "rustic"; appearance: "auto" | "light" | "dark".
     * Auto: dan = Light; noć (senzor/zalazak) = Dark; noć + spavanje (22–06) + night_amber_clock = Night Amber.
     */
    public static Palette select(String theme, String appearance, boolean night, boolean amberClock, int hour) {
        if ("tokyo".equals(theme)) { // uvek tamna; u vreme spavanja (ako je uključen) ćilibarni sat
            boolean bed = hour >= 22 || hour < 6;
            return night && amberClock && bed ? nightAmber() : tokyoNight(night);
        }
        if ("rustic".equals(theme)) { // vrednost "rustic" u prefs ostaje; od v0.7.1 to je Mocha (bez drveta)
            boolean bed = hour >= 22 || hour < 6;
            return night && amberClock && bed ? nightAmber() : mocha(night);
        }
        if ("bento".equals(theme)) {
            if ("light".equals(appearance)) return bentoAlabaster();
            if ("dark".equals(appearance)) return bentoGraphite(night);
            if (!night) return bentoAlabaster();
            boolean bed = hour >= 22 || hour < 6;
            return amberClock && bed ? nightAmber() : bentoGraphite(true);
        }
        if ("light".equals(appearance)) return liquidLight();
        if ("dark".equals(appearance)) return liquidDark(night);
        if (!night) return liquidLight();
        boolean bedtime = hour >= 22 || hour < 6;
        return amberClock && bedtime ? nightAmber() : liquidDark(true);
    }

    /**
     * Boje fluida za pozadinu: out[0..1] = osnova (gore → dole), out[2..6] = 5 orbova.
     * time: 0 zora, 1 dan, 2 sumrak, 3 noć; weather: 0 vedro, 1 oblačno, 2 kiša, 3 oluja.
     */
    public void liquidBackdrop(int time, int weather, int[] out) {
        if (lq == null) return;
        if (lq.mode == MODE_BENTO_LIGHT) { // topli kamen → lan/pesak → hladni alabaster, bez neona
            out[0] = 0xFFEFECE6; out[1] = 0xFFD8D3C9;
            out[2] = 0xFFF7F3EA; out[3] = 0xFFE4DFD5; out[4] = 0xFFEAE4D8; out[5] = 0xFFDDD8CF; out[6] = 0xFFF2EEE6;
            return;
        }
        if (lq.mode == MODE_TOKYO) { // mirna tamna osnova; „aurora" mrlje crta BackgroundView animirano
            out[0] = 0xFF1A1B26; out[1] = 0xFF13141C;
            out[2] = 0xFF1F2335; out[3] = 0xFF16161E; out[4] = 0xFF1D1F2E; out[5] = 0xFF15161E; out[6] = 0xFF1B1C28;
            return;
        }
        if (lq.mode == MODE_MOCHA) { // espresso → tamni kakao, jedva primetno toplo svetlo
            out[0] = 0xFF2B211B; out[1] = 0xFF15100D;
            out[2] = 0xFF3A2B22; out[3] = 0xFF221913; out[4] = 0xFF33261D; out[5] = 0xFF1B1410; out[6] = 0xFF2C211A;
            return;
        }
        if (lq.mode == MODE_BENTO_DARK) { // grafit sa jedva primetnim toplim svetlom
            out[0] = 0xFF171916; out[1] = 0xFF0D0E0C;
            out[2] = 0xFF22221D; out[3] = 0xFF141513; out[4] = 0xFF1E1C17; out[5] = 0xFF111210; out[6] = 0xFF1A1B18;
            return;
        }
        if (lq.mode == MODE_AMBER) {
            out[0] = 0xFF070504; out[1] = 0xFF120C07;
            out[2] = 0xFF2A1A08; out[3] = 0xFF1A1006; out[4] = 0xFF140D06; out[5] = 0xFF201407; out[6] = 0xFF0E0905;
            return;
        }
        if (lq.mode == MODE_LIGHT) {
            // Tahoe svetla pozadina: nebo-plava sa belim, cijan i lavanda talasima
            out[0] = 0xFFDCEBFA; out[1] = 0xFF8DB7EE;
            out[2] = 0xFF4F9DFF; out[3] = 0xFF8FDDF5; out[4] = 0xFFBBAEF7; out[5] = 0xFF6ACFE0; out[6] = 0xFF3D7FEB;
            if (time == 0) { out[4] = 0xFFF5B8A8; out[6] = 0xFFE9A0B8; }
            else if (time == 2) { out[4] = 0xFFC4A8F0; out[6] = 0xFFF0A08C; }
            if (weather >= 2) { out[0] = 0xFF9FB8CF; out[1] = 0xFF4A7593; out[3] = 0xFF6FA8B4; out[5] = 0xFF5F8FA8; }
            else if (weather == 1) { out[0] = 0xFFADC8E6; out[3] = 0xFF8FC4DE; }
            return;
        }
        // Tahoe tamna pozadina: duboka teget-ljubičasta sa plavim talasima
        out[0] = 0xFF070B1C; out[1] = 0xFF161B46;
        out[2] = 0xFF2A4FD6; out[3] = 0xFF1E7FBF; out[4] = 0xFF5B3FA8; out[5] = 0xFF1D3C8F; out[6] = 0xFF0F5A8A;
        if (time == 0) out[4] = 0xFF6B2E4F;
        else if (time == 2) { out[4] = 0xFF5A3A6E; out[6] = 0xFF6B4A2A; }
        if (weather == 3) { out[0] = 0xFF081226; out[2] = 0xFF1A3560; out[3] = 0xFF1F3A4F; }
    }

    /** out[0]=sjaj svetla (gore levo), out[1]=vinjeta (ivice). */
    public void background(int hour, int minute, int[] out) {
        if (lq != null) {
            out[0] = lq.mode == MODE_LIGHT ? 0x34FFFFFF : (lq.mode == MODE_DARK ? 0x14B8DCFF
                    : (lq.mode == MODE_BENTO_LIGHT ? 0x26FFF6E6 : (lq.mode == MODE_BENTO_DARK ? 0x0EFFE2B0 : (lq.mode == MODE_MOCHA ? 0x12FFC890 : (lq.mode == MODE_TOKYO ? 0x00000000 : 0x0CF59E0B)))));
            out[1] = lq.vignette;
            return;
        }
        if (night) {
            out[0] = 0x1C8A5A30;
            out[1] = 0xC0000000;
            return;
        }
        float t = hour + minute / 60f;
        int i = 0;
        while (i < KH.length - 2 && t >= KH[i + 1]) i++;
        float f = (t - KH[i]) / (float) (KH[i + 1] - KH[i]);
        out[0] = lerp(KG[i], KG[i + 1], f);
        out[1] = lerp(KV[i], KV[i + 1], f);
    }

    static int lerp(int a, int b, float f) {
        if (f < 0) f = 0;
        if (f > 1) f = 1;
        int aa = (a >>> 24), ar = (a >> 16) & 0xFF, ag = (a >> 8) & 0xFF, ab = a & 0xFF;
        int ba = (b >>> 24), br = (b >> 16) & 0xFF, bg = (b >> 8) & 0xFF, bb = b & 0xFF;
        return (Math.round(aa + (ba - aa) * f) << 24) | (Math.round(ar + (br - ar) * f) << 16)
                | (Math.round(ag + (bg - ag) * f) << 8) | Math.round(ab + (bb - ab) * f);
    }
}
