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
import java.util.Random;

import io.github.bentohub.ui.GlassBackdrop;
import io.github.bentohub.ui.Palette;
import io.github.bentohub.ui.TimeFmt;
import io.github.bentohub.weather.Forecast;
import io.github.bentohub.weather.WeatherStore;

/**
 * Pozadina „Rustic Glass": daske oraha sa sivim podtonom, generisane kodom jednom (256x384 RGB_565 ≈ 196 KB,
 * deli se između rotacija i ponovnih izgradnji UI-a), razvučene filtriranjem preko ekrana. Preko toga ide
 * sjaj svetla po dobu dana i vinjeta. Shaderi se prave jednom u minutu (refresh); onDraw ne alocira ništa.
 */
public class BackgroundView extends View {
    private static final int WW = 256, WH = 384, PLANKS = 8;
    private static Bitmap sWood;
    private static boolean sWoodNight;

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
        if (p.liquid) {
            ensureLiquid();
            refresh();
            return;
        }
        if (sWood == null || sWoodNight != p.night) {
            long t0 = System.currentTimeMillis();
            // bez recycle(): stari bitmap može još biti u display listi (API 16 „recycled bitmap" pad); GC ga oslobađa
            sWood = makeWood(p);
            sWoodNight = p.night;
            Log.i("BentoHub", "drvo generisano za " + (System.currentTimeMillis() - t0) + " ms");
        }
        refresh();
    }

    public void refresh() {
        int w = getWidth(), h = getHeight();
        if (pal != null && pal.liquid) ensureLiquid();
        if (w == 0 || h == 0 || pal == null) return;
        Calendar c = TimeFmt.now();
        pal.background(c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), cols);
        float r = (float) Math.hypot(w, h);
        glow.setShader(new RadialGradient(w * 0.12f, -h * 0.05f, r * 0.62f, cols[0], cols[0] & 0x00FFFFFF, Shader.TileMode.CLAMP));
        vig.setShader(new RadialGradient(w * 0.5f, h * 0.45f, r * 0.62f, new int[]{0, 0, cols[1]},
                new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
        invalidate();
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
        if (pal != null && pal.liquid) {
            Bitmap sh = GlassBackdrop.sharp;
            if (sh != null) c.drawBitmap(sh, null, dst, bmp);
        } else if (sWood != null && !sWood.isRecycled()) c.drawBitmap(sWood, null, dst, bmp);
        c.drawRect(0, 0, w, h, glow);
        c.drawRect(0, 0, w, h, vig);
    }

    // ================================================================ Liquid fluid (v0.6.0)
    private static String sKey;
    private static int[] sScratch; // jedan bafer za sve (najviše 256×192)
    private static final int[] BAYER = {0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5};
    private final int[] cols7 = new int[7];

    /** Pravi teksture samo kad se promeni (tema/izgled, orijentacija, vreme, doba dana). */
    private void ensureLiquid() {
        boolean portrait = io.github.bentohub.ui.Ui.portrait;
        Calendar c = TimeFmt.now();
        int hr = c.get(Calendar.HOUR_OF_DAY);
        int time = hr >= 5 && hr < 8 ? 0 : (hr >= 8 && hr < 17 ? 1 : (hr >= 17 && hr < 20 ? 2 : 3));
        int weather = weatherBucket();
        String key = pal.lq.mode + "/" + portrait + "/" + time + "/" + weather;
        if (key.equals(sKey) && GlassBackdrop.sharp != null) return;
        long t0 = System.currentTimeMillis();
        pal.liquidBackdrop(time, weather, cols7);
        int W = portrait ? 192 : 256, H = portrait ? 256 : 192;
        Bitmap sharp = GlassBackdrop.sharp;
        boolean sameSize = sharp != null && sharp.getWidth() == W && sharp.getHeight() == H && sharp.isMutable();
        if (!sameSize) sharp = Bitmap.createBitmap(W, H, Bitmap.Config.RGB_565);
        Bitmap frost = GlassBackdrop.frost;
        if (frost == null) frost = Bitmap.createBitmap(GlassBackdrop.FROST, GlassBackdrop.FROST, Bitmap.Config.RGB_565);
        if (sScratch == null) sScratch = new int[256 * 192];
        int[] px = sScratch;
        paintFluid(px, W, H, cols7, portrait);
        int[] fr = new int[GlassBackdrop.FROST * GlassBackdrop.FROST];
        makeFrost(px, W, H, fr);
        dither565(px, W, H);
        dither565(fr, GlassBackdrop.FROST, GlassBackdrop.FROST);
        sharp.setPixels(px, 0, W, 0, 0, W, H);   // isti bitmap kad se veličina ne menja: shaderi kartica ostaju važeći
        frost.setPixels(fr, 0, GlassBackdrop.FROST, 0, 0, GlassBackdrop.FROST, GlassBackdrop.FROST);
        GlassBackdrop.sharp = sharp;
        GlassBackdrop.frost = frost;
        sKey = key;
        Log.i("BentoHub", "liquid pozadina " + key + " za " + (System.currentTimeMillis() - t0) + " ms");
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

    /** Osnovni vertikalni gradijent + 5 orbova; opadanje t = 1 − d²/r² (bez sqrt/exp po pikselu). */
    private static void paintFluid(int[] px, int W, int H, int[] k, boolean portrait) {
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
                    float dx = x - orbs[o][0] * W, dy = y - orbs[o][1] * H, rad = orbs[o][2] * m;
                    float t = 1f - (dx * dx + dy * dy) / (rad * rad);
                    if (t <= 0f) continue;
                    t = t * t * 0.85f;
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

    /** Bayer 4×4 → tačne RGB_565 vrednosti (bez traka u gradijentu). */
    private static void dither565(int[] px, int W, int H) {
        for (int y = 0; y < H; y++) {
            for (int x = 0; x < W; x++) {
                int i = y * W + x;
                int c = px[i];
                float d = (BAYER[((y & 3) << 2) | (x & 3)] - 7.5f) / 16f;
                int r5 = clamp5(((c >> 16) & 255) / 255f * 31f + d);
                int g6 = clamp6(((c >> 8) & 255) / 255f * 63f + d);
                int b5 = clamp5((c & 255) / 255f * 31f + d);
                px[i] = 0xFF000000 | (((r5 << 3) | (r5 >> 2)) << 16) | (((g6 << 2) | (g6 >> 4)) << 8) | ((b5 << 3) | (b5 >> 2));
            }
        }
    }

    private static int clamp5(float v) {
        int i = Math.round(v);
        return i < 0 ? 0 : (i > 31 ? 31 : i);
    }

    private static int clamp6(float v) {
        int i = Math.round(v);
        return i < 0 ? 0 : (i > 63 ? 63 : i);
    }

    /** Horizontalne daske: talasasta žila (sin LUT), duge pruge, sitan šum, fuge i po jedan sastav po dasci. */
    private static Bitmap makeWood(Palette p) {
        float[] lut = new float[1024];
        for (int i = 0; i < 1024; i++) lut[i] = (float) (0.5 + 0.5 * Math.sin(i * Math.PI * 2 / 1024));
        Random rnd = new Random(0xB3E7L);
        int[] px = new int[WW * WH];
        float[] warp = new float[WW];
        float[] streak = new float[WW];
        int ph = WH / PLANKS;
        int dR = (p.woodDark >> 16) & 0xFF, dG = (p.woodDark >> 8) & 0xFF, dB = p.woodDark & 0xFF;
        int mR = (p.woodMid >> 16) & 0xFF, mG = (p.woodMid >> 8) & 0xFF, mB = p.woodMid & 0xFF;
        int lR = (p.woodLight >> 16) & 0xFF, lG = (p.woodLight >> 8) & 0xFF, lB = p.woodLight & 0xFF;
        int seam = p.woodSeam;
        int noise = 0x2545F491;
        for (int k = 0; k < PLANKS; k++) {
            double a = 2 + rnd.nextDouble() * 5, p1 = rnd.nextDouble() * 6.28, p2 = rnd.nextDouble() * 6.28;
            float freq = 0.30f + rnd.nextFloat() * 0.22f;
            float tone = 0.85f + rnd.nextFloat() * 0.3f;
            int joint = 40 + rnd.nextInt(WW - 80);
            for (int x = 0; x < WW; x++) {
                warp[x] = (float) (Math.sin(x * 0.021 + p1) * a + Math.sin(x * 0.067 + p2) * a * 0.35);
                streak[x] = (float) (1 + 0.07 * Math.sin(x * 0.013 + p2 * 2));
            }
            int y0 = k * ph, y1 = (k == PLANKS - 1) ? WH : y0 + ph;
            for (int y = y0; y < y1; y++) {
                int row = y * WW;
                if (y == y0 || y == y0 + 1) {
                    for (int x = 0; x < WW; x++) px[row + x] = seam;
                    continue;
                }
                for (int x = 0; x < WW; x++) {
                    if (x == joint) {
                        px[row + x] = seam;
                        continue;
                    }
                    float v = (y + warp[x] + k * 37) * freq;
                    float s = lut[((int) (v * 163)) & 1023];
                    float s3 = s * s * s;
                    float g = s3 * s3; // tanke tamne žile
                    noise ^= noise << 13;
                    noise ^= noise >>> 17;
                    noise ^= noise << 5;
                    float n = ((noise & 0xFF) - 128) / 2048f;
                    float lt = Math.max(0f, Math.min(1f, (0.35f + 0.4f * lut[((int) (v * 41)) & 1023] + n) * streak[x] * tone));
                    float r = mR + (lR - mR) * lt, gg = mG + (lG - mG) * lt, b = mB + (lB - mB) * lt;
                    float dk = g * 0.75f;
                    r += (dR - r) * dk;
                    gg += (dG - gg) * dk;
                    b += (dB - b) * dk;
                    px[row + x] = 0xFF000000 | (clamp(r) << 16) | (clamp(gg) << 8) | clamp(b);
                }
            }
        }
        Bitmap bm = Bitmap.createBitmap(WW, WH, Bitmap.Config.RGB_565);
        bm.setPixels(px, 0, WW, 0, 0, WW, WH);
        return bm;
    }

    private static int clamp(float v) {
        int i = (int) v;
        return i < 0 ? 0 : (i > 255 ? 255 : i);
    }
}
