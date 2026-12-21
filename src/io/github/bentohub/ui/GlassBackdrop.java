package io.github.bentohub.ui;

import android.graphics.Bitmap;

/**
 * Deljene teksture za Liquid Glass (v0.6.0), ~104 KB ukupno:
 * <ul>
 * <li>{@code sharp}: pozadinski fluid 256×192 (uspravno 192×256), ARGB_8888 bez dithera (glatko pri uvećanju).</li>
 * <li>{@code frost}: 64×64 ARGB_8888, umanjen + 2× box blur + vibrancy (+32 % zasićenja); kartice ga crtaju
 * kroz BitmapShader kao „prelomljenu" pozadinu (bez pravog blur-a).</li>
 * </ul>
 * Pravilo: bitmap se NIKAD ne reciklira ručno (API 16 „recycled bitmap" pad pri rotaciji). Kad se menja doba
 * dana/vreme, pikseli se prepisuju u ISTI bitmap (setPixels), pa postojeći shaderi kartica ostaju važeći.
 */
public final class GlassBackdrop {
    /** Ako Mali-400 pokaže artefakte BitmapShader-a na zaobljenim karticama: false = samo gradijent stakla. */
    public static final boolean USE_SHADER_FROST = true;
    public static final int FROST = 64;

    public static volatile Bitmap sharp, frost;
    /** Veličina i položaj pozadine u prozoru (za mapiranje kartice na frost teksturu). */
    public static volatile int bgW, bgH, bgX, bgY;

    private GlassBackdrop() {
    }
}
