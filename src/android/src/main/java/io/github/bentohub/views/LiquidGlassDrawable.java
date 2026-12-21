package io.github.bentohub.views;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.view.View;

import io.github.bentohub.ui.GlassBackdrop;
import io.github.bentohub.ui.Palette;

/**
 * Liquid Glass kartica bez blur-a, najviše 4 prolaza (+ kosina na glavnim karticama i trakama):
 * 1) meka senka nadole (samo Z1 glavne kartice i Z2 trake), 2) „prelomljena" pozadina: BitmapShader frost teksture
 * mapiran na položaj kartice sa lupom 1,08×, 3) telo + meniskus u jednom 4-stop gradijentu, 4) rub 1 px na
 * centrima piksela sa dijagonalnim dvostrukim odsjajem.
 * Shaderi se prave u konstruktoru/onBoundsChange (layout), nikad u draw(); draw() ne alocira ništa.
 */
public class LiquidGlassDrawable extends Drawable {
    public static final int Z1 = 0, DENSE = 1, Z2 = 2;

    private final Palette p;
    private final int level;
    private final boolean hero;
    private final float radius;
    private final Paint shadowP = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint frostP = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint bodyP = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rimP = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bevelP = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rf = new RectF();
    private final Matrix m = new Matrix();
    private final int[] loc = new int[2];
    private BitmapShader frost;
    private int lastX = Integer.MIN_VALUE, lastY = Integer.MIN_VALUE, lastW, lastH;

    /**
     * @param level Z1 (kartica), DENSE (gusta lista: više „mleka"), Z2 (plutajuća traka iznad sadržaja)
     * @param hero  senka + unutrašnja kosina (glavne kartice i trake; ugnežđeni elementi bez)
     */
    public LiquidGlassDrawable(Palette p, int level, float radiusPx, boolean hero) {
        this.p = p;
        this.level = level;
        this.hero = hero;
        this.radius = radiusPx;
        shadowP.setColor(p.lq.shadow);
        rimP.setStyle(Paint.Style.STROKE);
        rimP.setStrokeWidth(1f);
        bevelP.setStyle(Paint.Style.STROKE);
        bevelP.setStrokeWidth(1f);
        Bitmap f = GlassBackdrop.frost;
        if (GlassBackdrop.USE_SHADER_FROST && f != null) {
            frost = new BitmapShader(f, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            frostP.setShader(frost);
        }
    }

    private int[] stops() {
        return level == DENSE ? p.lq.dense : (level == Z2 ? p.lq.z2 : p.lq.z1);
    }

    @Override
    protected void onBoundsChange(Rect b) {
        float bottom = b.bottom - (hero ? 4 : 0);
        bodyP.setShader(new LinearGradient(0, b.top, 0, bottom, stops(), new float[]{0f, 0.28f, 0.68f, 1f},
                Shader.TileMode.CLAMP));
        rimP.setShader(new LinearGradient(b.left, b.top, b.right, bottom, p.lq.rim, new float[]{0f, 0.35f, 0.7f, 1f},
                Shader.TileMode.CLAMP));
        float diag = Math.min(b.width(), bottom - b.top) * 0.6f;
        bevelP.setShader(new LinearGradient(b.left, b.top, b.left + diag, b.top + diag, p.lq.bevel[0], p.lq.bevel[1],
                Shader.TileMode.CLAMP));
        lastX = Integer.MIN_VALUE; // matrica frost-a se računa ponovo
    }

    /** Frost tekstura prekriva celu pozadinu: tačka ekrana (x, y) → (x·64/W, y·64/H); plus lupa 1,08×. */
    private void updateFrostMatrix(Rect b) {
        Callback cb = getCallback();
        while (cb instanceof Drawable) cb = ((Drawable) cb).getCallback(); // npr. InsetDrawable oko kapsule
        int bw = GlassBackdrop.bgW, bh = GlassBackdrop.bgH;
        if (!(cb instanceof View) || bw <= 0 || bh <= 0 || b.width() <= 0 || b.height() <= 0) return;
        View v = (View) cb;
        if (v.getWidth() <= 0) return;
        v.getLocationInWindow(loc);
        int x = loc[0] - GlassBackdrop.bgX, y = loc[1] - GlassBackdrop.bgY;
        if (x == lastX && y == lastY && bw == lastW && bh == lastH) return;
        lastX = x;
        lastY = y;
        lastW = bw;
        lastH = bh;
        m.setScale(bw / (float) GlassBackdrop.FROST, bh / (float) GlassBackdrop.FROST);
        m.postTranslate(-x, -y);
        m.postScale(1.08f, 1.08f, b.exactCenterX(), b.exactCenterY());
        frost.setLocalMatrix(m);
    }

    @Override
    public void draw(Canvas c) {
        Rect b = getBounds();
        float l = b.left, t = b.top, r = b.right, bot = b.bottom - (hero ? 4 : 0);
        if (hero) {
            rf.set(l + 2, t + 4, r - 2, b.bottom);
            c.drawRoundRect(rf, radius, radius, shadowP);
        }
        rf.set(l, t, r, bot);
        if (frost != null) {
            updateFrostMatrix(b);
            c.drawRoundRect(rf, radius, radius, frostP);
        }
        c.drawRoundRect(rf, radius, radius, bodyP);
        // rub tačno na centrima piksela (160 dpi: 1 dp = 1 px)
        rf.set(l + 0.5f, t + 0.5f, r - 0.5f, bot - 0.5f);
        float rr = Math.max(0f, radius - 0.5f);
        c.drawRoundRect(rf, rr, rr, rimP);
        if (hero) {
            rf.set(l + 1.5f, t + 1.5f, r - 1.5f, bot - 1.5f);
            float br = Math.max(0f, radius - 1.5f);
            c.drawRoundRect(rf, br, br, bevelP);
        }
    }

    @Override
    public void setAlpha(int alpha) {
    }

    @Override
    public void setColorFilter(ColorFilter cf) {
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
