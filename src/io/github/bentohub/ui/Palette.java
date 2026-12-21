package io.github.bentohub.ui;

/**
 * „Rustic Glass": orah sa sivim podtonom kao pozadina, kartice kao matirano staklo (macOS Tahoe / Liquid Glass
 * inspiracija). Dan = topla zemljana paleta, noć = tamni orah + ćilibar.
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

    // Svetlo kroz prozor po satu (sjaj gore levo): jutro toplo, podne neutralno, veče ćilibar, noć skoro ništa.
    private static final int[] KH = {0, 5, 7, 10, 14, 18, 20, 24};
    private static final int[] KG = {0x10A08A70, 0x18B09070, 0x38FFC890, 0x30F2E6D8, 0x2CEDE6DE, 0x3CFFB070, 0x20C08060, 0x10A08A70};
    private static final int[] KV = {0xB0000000, 0xA8000000, 0x80000000, 0x70000000, 0x70000000, 0x88000000, 0xA0000000, 0xB0000000};

    private Palette(boolean night, int text, int textDim, int textFaint, int accent, int accent2, int onAccent,
                    int cardFill, int cardStroke, int inner, int chip, int warn, int ok,
                    int gTop, int gMid, int gBot, int wDark, int wMid, int wLight, int wSeam, Lq lq) {
        this.lq = lq;
        this.liquid = lq != null;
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

    public static Palette day() {
        return new Palette(false,
                0xFFF4EEE7, 0xFFC4B8AB, 0xFF8F8478,
                0xFFE2A26A, 0xFFA9B98F, 0xFF1E140C,
                0x24EDE6DE, 0x38F6F0EA, 0x30140E0A, 0x1CEDE6DE,
                0xFFEA7A63, 0xFFA6CC8C,
                0x34F2ECE6, 0x3A2A231F, 0x4A211B18,
                0xFF241D19, 0xFF4A3D33, 0xFF66574A, 0xFF120E0C, null);
    }

    public static Palette night() {
        return new Palette(true,
                0xFFE8D2B4, 0xFFA48E74, 0xFF6A5B4B,
                0xFFF0A659, 0xFFC98A5C, 0xFF1A0F06,
                0x14FFE2C0, 0x26FFD8B0, 0x3A000000, 0x10FFE2C0,
                0xFFFF7A5C, 0xFFC9B36A,
                0x24FFE2C0, 0x50140F0C, 0x60100C0A,
                0xFF130F0D, 0xFF221B17, 0xFF2E2620, 0xFF090706, null);
    }

    // ================================================================ Liquid Glass (v0.6.0)
    public static final int MODE_LIGHT = 0, MODE_DARK = 1, MODE_AMBER = 2;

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
        Lq q = new Lq(MODE_LIGHT,
                new int[]{0x8EFFFFFF, 0x5CFFFFFF, 0x4CF0F6FF, 0x78E4EFFD},
                new int[]{0xAAFFFFFF, 0x96FFFFFF, 0x90F4F8FF, 0xA6EAF2FD},
                new int[]{0xA6FFFFFF, 0x78FFFFFF, 0x6AF4F8FF, 0x8CE8F1FD},
                new int[]{0xF2FFFFFF, 0x48FFFFFF, 0x28FFFFFF, 0x888ECBFF},
                new int[]{0x50FFFFFF, 0x00FFFFFF},
                0x220A2044, 0xF8FFFFFF, 0x1F0A2044, 0xFF0066DD, 0xD00B1A2E,
                0x220B1A2E, 0xF5FFFFFF, 0xFF0B1A2E, 0xFF007AFF, 0x33007AFF, 0x30061A3D);
        return new Palette(false, 0xFF0B1A2E, 0xFF3D526D, 0xFF5A6F89, 0xFF007AFF, 0xFF0A8FA8, 0xFFFFFFFF,
                0x8EFFFFFF, 0x48FFFFFF, 0x48FFFFFF, 0x38FFFFFF, 0xFFD92D20, 0xFF1F9D55,
                q.z1[0], q.z1[1], q.z1[3], 0, 0, 0, 0, q);
    }

    /** Liquid Dark: belo mastilo na dimljenom škriljac-staklu iznad dubokog kobalt fluida. */
    public static Palette liquidDark(boolean nightCtx) {
        Lq q = new Lq(MODE_DARK,
                new int[]{0x7A2A3A52, 0x680C172B, 0x5C0B1628, 0x80091221},
                new int[]{0x8E2A3A52, 0x7C0C172B, 0x700B1628, 0x94091221},
                new int[]{0x8A33445E, 0x700E1A30, 0x660D192C, 0x880A1424},
                new int[]{0xC8FFFFFF, 0x22FFFFFF, 0x16FFFFFF, 0x689CD8FF},
                new int[]{0x28FFFFFF, 0x00FFFFFF},
                0x28000000, 0xF0FFFFFF, 0x30000000, 0xFF07172B, 0xE6FFFFFF,
                0x30000000, 0xEBFFFFFF, 0xFF07172B, 0xFF6AD8FF, 0x336AD8FF, 0x70000814);
        return new Palette(nightCtx, 0xF7FFFFFF, 0xFFC7D6EA, 0xFF8DA4C2, 0xFF0A84FF, 0xFF38BDF8, 0xFFFFFFFF,
                0x680C172B, 0x22FFFFFF, 0x20FFFFFF, 0x18FFFFFF, 0xFFFB7185, 0xFF4ADE80,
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
        if ("rustic".equals(theme)) return night ? night() : day();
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
        if (lq.mode == MODE_AMBER) {
            out[0] = 0xFF070504; out[1] = 0xFF120C07;
            out[2] = 0xFF2A1A08; out[3] = 0xFF1A1006; out[4] = 0xFF140D06; out[5] = 0xFF201407; out[6] = 0xFF0E0905;
            return;
        }
        if (lq.mode == MODE_LIGHT) {
            out[0] = 0xFFB8D6F5; out[1] = 0xFF5D9BE6;
            out[2] = 0xFF3D8BFD; out[3] = 0xFF7FD3F7; out[4] = 0xFF9AA8F5; out[5] = 0xFF57C7D9; out[6] = 0xFF2F6FE0;
            if (time == 0) { out[4] = 0xFFF5B8A8; out[6] = 0xFFE9A0B8; }
            else if (time == 2) { out[4] = 0xFFC4A8F0; out[6] = 0xFFF0A08C; }
            if (weather >= 2) { out[0] = 0xFF9FB8CF; out[1] = 0xFF4A7593; out[3] = 0xFF6FA8B4; out[5] = 0xFF5F8FA8; }
            else if (weather == 1) { out[0] = 0xFFADC8E6; out[3] = 0xFF8FC4DE; }
            return;
        }
        out[0] = 0xFF0B1A33; out[1] = 0xFF16325C;
        out[2] = 0xFF1E4FA8; out[3] = 0xFF0F6E80; out[4] = 0xFF3B2F7A; out[5] = 0xFF14508F; out[6] = 0xFF0A2E5C;
        if (time == 0) out[4] = 0xFF6B2E4F;
        else if (time == 2) { out[4] = 0xFF5A3A6E; out[6] = 0xFF6B4A2A; }
        if (weather == 3) { out[0] = 0xFF081226; out[2] = 0xFF1A3560; out[3] = 0xFF1F3A4F; }
    }

    /** out[0]=sjaj svetla (gore levo), out[1]=vinjeta (ivice). */
    public void background(int hour, int minute, int[] out) {
        if (lq != null) {
            out[0] = lq.mode == MODE_LIGHT ? 0x34FFFFFF : (lq.mode == MODE_DARK ? 0x14B8DCFF : 0x0CF59E0B);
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
