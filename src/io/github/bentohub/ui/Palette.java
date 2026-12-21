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

    // Svetlo kroz prozor po satu (sjaj gore levo): jutro toplo, podne neutralno, veče ćilibar, noć skoro ništa.
    private static final int[] KH = {0, 5, 7, 10, 14, 18, 20, 24};
    private static final int[] KG = {0x10A08A70, 0x18B09070, 0x38FFC890, 0x30F2E6D8, 0x2CEDE6DE, 0x3CFFB070, 0x20C08060, 0x10A08A70};
    private static final int[] KV = {0xB0000000, 0xA8000000, 0x80000000, 0x70000000, 0x70000000, 0x88000000, 0xA0000000, 0xB0000000};

    private Palette(boolean night, int text, int textDim, int textFaint, int accent, int accent2, int onAccent,
                    int cardFill, int cardStroke, int inner, int chip, int warn, int ok,
                    int gTop, int gMid, int gBot, int wDark, int wMid, int wLight, int wSeam) {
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
                0x2AF2ECE6, 0x16E6DED6, 0x1EDCD2C8,
                0xFF241D19, 0xFF4A3D33, 0xFF66574A, 0xFF120E0C);
    }

    public static Palette night() {
        return new Palette(true,
                0xFFE8D2B4, 0xFFA48E74, 0xFF6A5B4B,
                0xFFF0A659, 0xFFC98A5C, 0xFF1A0F06,
                0x14FFE2C0, 0x26FFD8B0, 0x3A000000, 0x10FFE2C0,
                0xFFFF7A5C, 0xFFC9B36A,
                0x22FFE2C0, 0x0EFFE2C0, 0x14FFD8B0,
                0xFF130F0D, 0xFF221B17, 0xFF2E2620, 0xFF090706);
    }

    /** out[0]=sjaj svetla (gore levo), out[1]=vinjeta (ivice). */
    public void background(int hour, int minute, int[] out) {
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
