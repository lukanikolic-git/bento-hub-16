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

import io.github.bentohub.ui.Palette;
import io.github.bentohub.ui.TimeFmt;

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
        if (sWood == null || sWoodNight != p.night) {
            long t0 = System.currentTimeMillis();
            Bitmap old = sWood;
            sWood = makeWood(p);
            sWoodNight = p.night;
            if (old != null) old.recycle();
            Log.i("BentoHub", "drvo generisano za " + (System.currentTimeMillis() - t0) + " ms");
        }
        refresh();
    }

    public void refresh() {
        int w = getWidth(), h = getHeight();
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
        refresh();
    }

    @Override
    protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight();
        if (sWood != null && !sWood.isRecycled()) c.drawBitmap(sWood, null, dst, bmp);
        c.drawRect(0, 0, w, h, glow);
        c.drawRect(0, 0, w, h, vig);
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
