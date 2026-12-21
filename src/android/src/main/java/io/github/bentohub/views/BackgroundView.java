package io.github.bentohub.views;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.Shader;
import android.util.Log;
import android.view.View;

import java.util.Calendar;

import io.github.bentohub.ui.GlassBackdrop;
import io.github.bentohub.ui.Palette;
import io.github.bentohub.ui.TimeFmt;
import io.github.bentohub.weather.Forecast;
import io.github.bentohub.weather.WeatherStore;

/**
 * Pozadina: glatki fluid 256×192 ARGB_8888 (≈ 192 KB, deli se između rotacija i ponovnih izgradnji UI-a),
 * razvučen filtriranjem preko ekrana, plus sjaj i vinjeta. Shaderi se prave u refresh(); onDraw ne alocira ništa.
 */
public class BackgroundView extends View {

    private final Paint bmp = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
    private final Paint glow = new Paint();
    private final Paint vig = new Paint();
    private final Rect dst = new Rect();
    private final int[] cols = new int[2];
    private Palette pal;

    public BackgroundView(Context c) {
        super(c);
        glow.setDither(true);
        vig.setDither(true);
    }

    public void setPalette(Palette p) {
        pal = p;
        refresh();
    }

    /** Poslednje stanje za koje su napravljeni shaderi; refresh() svakog minuta ne radi ništa dok se ono ne promeni. */
    private int lastW, lastH, lastGlow, lastVig, seenVersion = -1;

    public void refresh() {
        int w = getWidth(), h = getHeight();
        if (pal != null) ensureLiquid();
        if (w == 0 || h == 0 || pal == null) return;
        pal.background(cols);
        boolean dirty = seenVersion != sVersion; // deljena tekstura je prepisana (možda iz druge pozadine)
        seenVersion = sVersion;
        if (w != lastW || h != lastH || cols[0] != lastGlow || cols[1] != lastVig) {
            float r = (float) Math.hypot(w, h);
            glow.setShader(new RadialGradient(w * 0.12f, -h * 0.05f, r * 0.62f, cols[0], cols[0] & 0x00FFFFFF, Shader.TileMode.CLAMP));
            vig.setShader(new RadialGradient(w * 0.5f, h * 0.45f, r * 0.62f, new int[]{0, 0, cols[1]},
                    new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
            lastW = w;
            lastH = h;
            lastGlow = cols[0];
            lastVig = cols[1];
            dirty = true;
        }
        if (dirty) invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        dst.set(0, 0, w, h);
        GlassBackdrop.bgW = w;
        GlassBackdrop.bgH = h;
        locDirty = true;
        refresh();
    }

    private boolean locDirty = true;
    private final int[] loc = new int[2];

    @Override
    protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight();
        if (locDirty && w > 0) { // položaj u prozoru tek posle prvog layout-a (ne u onSizeChanged)
            getLocationInWindow(loc);
            GlassBackdrop.bgX = loc[0];
            GlassBackdrop.bgY = loc[1];
            locDirty = false;
        }
        if (pal != null) {
            Bitmap sh = GlassBackdrop.sharp;
            if (sh != null) c.drawBitmap(sh, null, dst, bmp);
        }
        if (pal != null && pal.tiling) drawAurora(c, w, h);
        c.drawRect(0, 0, w, h, glow);
        c.drawRect(0, 0, w, h, vig);
    }

    // ================================================================ Tokyo Night „aurora" (v0.8.0)
    /**
     * Tri meke mrlje (plava, ljubičasta, cijan) polako plove po tamnoj pozadini, kao animirani wallpaper na
     * Hyprland/Sway rice-u. Mrlje su gotove 128×128 slike (jednom, ≈ 192 KB); u onDraw se samo pomeraju
     * (sin putanje, bez alokacija), ~10 fps. Staje kad aplikacija nije u prvom planu ili radi čuvar ekrana.
     */
    private static Bitmap[] sBlobs;
    private static final int[] BLOB = {0x7AA2F7, 0xBB9AF7, 0x7DCFFF};
    private static final int[] BLOB_A = {0x66, 0x52, 0x40};
    private static final float[] SX = {0.061f, 0.047f, 0.083f}, SY = {0.053f, 0.071f, 0.039f}, PH = {0.0f, 2.1f, 4.2f};
    private final android.graphics.RectF blobR = new android.graphics.RectF();
    private boolean animating;

    public void setAnimating(boolean on) {
        boolean a = on && pal != null && pal.tiling;
        if (a == animating) return;
        animating = a;
        if (a) invalidate();
    }

    private static Bitmap[] blobs() {
        if (sBlobs != null) return sBlobs;
        int n = 128;
        Bitmap[] out = new Bitmap[BLOB.length];
        int[] px = new int[n * n];
        for (int k = 0; k < BLOB.length; k++) {
            for (int y = 0; y < n; y++) {
                for (int x = 0; x < n; x++) {
                    float dx = (x + 0.5f) / n * 2f - 1f, dy = (y + 0.5f) / n * 2f - 1f;
                    float t = 1f - (dx * dx + dy * dy);
                    if (t < 0f) t = 0f;
                    t = t * t * t;
                    px[y * n + x] = ((int) (BLOB_A[k] * t) << 24) | BLOB[k];
                }
            }
            out[k] = Bitmap.createBitmap(px, n, n, Bitmap.Config.ARGB_8888);
        }
        sBlobs = out;
        return out;
    }

    private void drawAurora(Canvas c, int w, int h) {
        Bitmap[] b = blobs();
        float t = android.os.SystemClock.uptimeMillis() / 1000f;
        float size = Math.max(w, h) * 0.8f;
        for (int k = 0; k < b.length; k++) {
            float cx = w * (0.5f + 0.40f * (float) Math.sin(t * SX[k] + PH[k]));
            float cy = h * (0.5f + 0.36f * (float) Math.sin(t * SY[k] + PH[k] * 1.7f));
            blobR.set(cx - size / 2f, cy - size / 2f, cx + size / 2f, cy + size / 2f);
            c.drawBitmap(b[k], null, blobR, bmp);
        }
        if (animating) postInvalidateDelayed(125); // ~8 fps (test v0.8.0: 11 % CPU pri 10 fps)
    }

    // ================================================================ Liquid fluid (v0.6.0)
    /** Ključ poslednje teksture (mode/portrait/time/weather spakovani u int, bez String-a svakog minuta). */
    private static int sKey = -1;
    /** Raste svaki put kad se deljena tekstura prepiše; svaka pozadina tada mora ponovo da se nacrta. */
    private static int sVersion;
    private static int[] sScratch; // jedan bafer za sve (najviše 256×192)
    private final int[] cols7 = new int[7];

    /** Pravi teksture samo kad se promeni (tema/izgled, orijentacija, vreme, doba dana). */
    private void ensureLiquid() {
        boolean portrait = io.github.bentohub.ui.Ui.portrait;
        Calendar c = TimeFmt.now();
        int hr = c.get(Calendar.HOUR_OF_DAY);
        int time = hr >= 5 && hr < 8 ? 0 : (hr >= 8 && hr < 17 ? 1 : (hr >= 17 && hr < 20 ? 2 : 3));
        int weather = weatherBucket();
        int key = (((pal.lq.mode << 1) | (portrait ? 1 : 0)) << 4) | (time << 2) | weather;
        if (key == sKey && GlassBackdrop.sharp != null) return;
        long t0 = System.currentTimeMillis();
        pal.liquidBackdrop(time, weather, cols7);
        int W = portrait ? 192 : 256, H = portrait ? 256 : 192;
        Bitmap sharp = GlassBackdrop.sharp;
        boolean sameSize = sharp != null && sharp.getWidth() == W && sharp.getHeight() == H && sharp.isMutable()
                && sharp.getConfig() == Bitmap.Config.ARGB_8888;
        if (!sameSize) sharp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Bitmap frost = GlassBackdrop.frost;
        if (frost == null || frost.getConfig() != Bitmap.Config.ARGB_8888) frost = Bitmap.createBitmap(GlassBackdrop.FROST, GlassBackdrop.FROST, Bitmap.Config.ARGB_8888);
        if (sScratch == null) sScratch = new int[256 * 192];
        int[] px = sScratch;
        paintFluid(px, W, H, cols7, portrait, pal.bento);
        int[] fr = new int[GlassBackdrop.FROST * GlassBackdrop.FROST];
        makeFrost(px, W, H, fr);
        sharp.setPixels(px, 0, W, 0, 0, W, H);   // isti bitmap kad se veličina ne menja: shaderi kartica ostaju važeći
        frost.setPixels(fr, 0, GlassBackdrop.FROST, 0, 0, GlassBackdrop.FROST, GlassBackdrop.FROST);
        GlassBackdrop.sharp = sharp;
        GlassBackdrop.frost = frost;
        sKey = key;
        sVersion++;
        Log.i("BentoHub", "liquid pozadina " + pal.lq.mode + "/" + portrait + "/" + time + "/" + weather + " za "
                + (System.currentTimeMillis() - t0) + " ms");
        invalidate();
    }

    private static int weatherBucket() {
        Forecast f = WeatherStore.current();
        if (f == null) return 0;
        int code = f.code;
        if (code >= 95) return 3;
        if ((code >= 51 && code <= 67) || (code >= 80 && code <= 82)) return 2;
        if (code >= 2) return 1;
        return 0;
    }

    /**
     * Osnovni vertikalni gradijent + 5 orbova; opadanje t = (1 − d²/r²)³ (glatko do nule, bez vidljive ivice kruga).
     * ARGB_8888 bez dithera: ranije 565 + Bayer šara se pri uvećanju 4× videla kao tačkice. Bento/Mocha: blaži orbovi.
     */
    private static void paintFluid(int[] px, int W, int H, int[] k, boolean portrait, boolean calm) {
        float amp = calm ? 0.55f : 0.85f, grow = calm ? 1.35f : 1.15f;
        float[][] orbs = portrait
                ? new float[][]{{0.20f, 0.12f, 0.75f}, {0.85f, 0.30f, 0.65f}, {0.30f, 0.62f, 0.70f}, {0.80f, 0.85f, 0.60f}, {0.05f, 0.95f, 0.55f}}
                : new float[][]{{0.12f, 0.18f, 0.55f}, {0.78f, 0.12f, 0.50f}, {0.55f, 0.78f, 0.60f}, {0.08f, 0.88f, 0.45f}, {0.95f, 0.75f, 0.50f}};
        float m = Math.max(W, H);
        int b0 = k[0], b1 = k[1];
        for (int y = 0; y < H; y++) {
            float fy = y / (float) (H - 1);
            float br = ((b0 >> 16) & 255) + (((b1 >> 16) & 255) - ((b0 >> 16) & 255)) * fy;
            float bg = ((b0 >> 8) & 255) + (((b1 >> 8) & 255) - ((b0 >> 8) & 255)) * fy;
            float bb = (b0 & 255) + ((b1 & 255) - (b0 & 255)) * fy;
            for (int x = 0; x < W; x++) {
                float r = br, g = bg, b = bb;
                for (int o = 0; o < 5; o++) {
                    float dx = x - orbs[o][0] * W, dy = y - orbs[o][1] * H, rad = orbs[o][2] * m * grow;
                    float t = 1f - (dx * dx + dy * dy) / (rad * rad);
                    if (t <= 0f) continue;
                    t = t * t * t * amp;
                    int c = k[2 + o];
                    r += (((c >> 16) & 255) - r) * t;
                    g += (((c >> 8) & 255) - g) * t;
                    b += ((c & 255) - b) * t;
                }
                px[y * W + x] = 0xFF000000 | ((int) r << 16) | ((int) g << 8) | (int) b;
            }
        }
    }

    /** 64×64: prosek blokova, 2 prolaza box blur-a (r = 2), pa vibrancy +32 % (luma + (c − luma)·1,32). */
    private static void makeFrost(int[] src, int W, int H, int[] out) {
        int F = GlassBackdrop.FROST;
        int[] tmp = new int[F * F];
        for (int fy = 0; fy < F; fy++) {
            int y0 = fy * H / F, y1 = Math.max(y0 + 1, (fy + 1) * H / F);
            for (int fx = 0; fx < F; fx++) {
                int x0 = fx * W / F, x1 = Math.max(x0 + 1, (fx + 1) * W / F);
                int r = 0, g = 0, b = 0, n = 0;
                for (int y = y0; y < y1; y++)
                    for (int x = x0; x < x1; x++) {
                        int c = src[y * W + x];
                        r += (c >> 16) & 255;
                        g += (c >> 8) & 255;
                        b += c & 255;
                        n++;
                    }
                out[fy * F + fx] = 0xFF000000 | (r / n << 16) | (g / n << 8) | b / n;
            }
        }
        for (int pass = 0; pass < 2; pass++) {
            boxBlur(out, tmp, F, true);
            boxBlur(tmp, out, F, false);
        }
        for (int i = 0; i < out.length; i++) {
            int c = out[i];
            int r = (c >> 16) & 255, g = (c >> 8) & 255, b = c & 255;
            int l = (r * 77 + g * 150 + b * 29) >> 8;
            r = clamp(l + (r - l) * 1.32f);
            g = clamp(l + (g - l) * 1.32f);
            b = clamp(l + (b - l) * 1.32f);
            out[i] = 0xFF000000 | (r << 16) | (g << 8) | b;
        }
    }

    private static void boxBlur(int[] in, int[] out, int F, boolean horiz) {
        for (int a = 0; a < F; a++) {
            for (int i = 0; i < F; i++) {
                int r = 0, g = 0, b = 0;
                for (int d = -2; d <= 2; d++) {
                    int j = Math.max(0, Math.min(F - 1, i + d));
                    int c = horiz ? in[a * F + j] : in[j * F + a];
                    r += (c >> 16) & 255;
                    g += (c >> 8) & 255;
                    b += c & 255;
                }
                out[horiz ? a * F + i : i * F + a] = 0xFF000000 | (r / 5 << 16) | (g / 5 << 8) | b / 5;
            }
        }
    }

    private static int clamp(float v) {
        int i = (int) v;
        return i < 0 ? 0 : (i > 255 ? 255 : i);
    }
}
