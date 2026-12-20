package io.github.bentohub.ui;

/** Boje za dnevni (hladni, atmosferični) i noćni (topli, smireni) režim. */
public final class Palette {
    public final boolean night;
    public final int text, textDim, textFaint;
    public final int accent, accent2, onAccent;
    public final int cardFill, cardStroke, inner, chip;
    public final int warn, ok;

    // Ključni kadrovi gradijenta po satu (dnevni režim): vrh, dno, sjaj.
    private static final int[] KH = {0, 5, 7, 10, 14, 18, 20, 24};
    private static final int[] KT = {0xFF0A0F1E, 0xFF111434, 0xFF2A2142, 0xFF0F223A, 0xFF10263B, 0xFF2C1E3B, 0xFF141A34, 0xFF0A0F1E};
    private static final int[] KB = {0xFF04060C, 0xFF070812, 0xFF0D0F20, 0xFF08111F, 0xFF091421, 0xFF0E0D1F, 0xFF070A16, 0xFF04060C};
    private static final int[] KG = {0x381E2A5A, 0x40333A6A, 0x506A3A5A, 0x421E4A7A, 0x421E5A7A, 0x506A3A4A, 0x3C2A2A5A, 0x381E2A5A};

    private Palette(boolean night, int text, int textDim, int textFaint, int accent, int accent2, int onAccent,
                    int cardFill, int cardStroke, int inner, int chip, int warn, int ok) {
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
    }

    public static Palette day() {
        return new Palette(false,
                0xFFEEF2F8, 0xFF9AA6B8, 0xFF5F6B7D,
                0xFF7CC4FF, 0xFFB69CFF, 0xFF08111E,
                0x14FFFFFF, 0x22FFFFFF, 0x26000000, 0x10FFFFFF,
                0xFFFF6B5E, 0xFF5BD6A0);
    }

    public static Palette night() {
        return new Palette(true,
                0xFFE6D5BE, 0xFF9C8A74, 0xFF62564A,
                0xFFFFB067, 0xFFE58F6B, 0xFF1A0F06,
                0x10FFE6CC, 0x1CFFD9B0, 0x2E000000, 0x0CFFE6CC,
                0xFFFF7A5C, 0xFFC9B36A);
    }

    /** out[0]=vrh, out[1]=dno, out[2]=sjaj. */
    public void background(int hour, int minute, int[] out) {
        if (night) {
            out[0] = 0xFF150F0B;
            out[1] = 0xFF060403;
            out[2] = 0x3A60381A;
            return;
        }
        float t = hour + minute / 60f;
        int i = 0;
        while (i < KH.length - 2 && t >= KH[i + 1]) i++;
        float f = (t - KH[i]) / (float) (KH[i + 1] - KH[i]);
        out[0] = lerp(KT[i], KT[i + 1], f);
        out[1] = lerp(KB[i], KB[i + 1], f);
        out[2] = lerp(KG[i], KG[i + 1], f);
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
