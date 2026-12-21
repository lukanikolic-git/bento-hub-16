package io.github.bentohub.views;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ObjectAnimator;
import android.content.Context;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.FrameLayout;

/**
 * Red koji se prevlači levo/desno (API 16: VelocityTracker + ObjectAnimator, bez RecyclerView/ItemTouchHelper).
 * Pozadina (labele akcija) je ispod, sadržaj (front) se pomera.
 */
public class SwipeRow extends FrameLayout {
    public interface Listener {
        void onSwiped(SwipeRow row, boolean right);
    }

    private final View front;
    private final View bgRight, bgLeft;
    private final int slop;
    private VelocityTracker vt;
    private float downX, downY;
    private boolean dragging;
    private Listener listener;
    public Object tag2;

    public SwipeRow(Context c, View bgRight, View bgLeft, View front) {
        super(c);
        this.bgRight = bgRight;
        this.bgLeft = bgLeft;
        this.front = front;
        addView(bgRight, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        addView(bgLeft, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        addView(front, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        bgRight.setVisibility(INVISIBLE);
        bgLeft.setVisibility(INVISIBLE);
        slop = ViewConfiguration.get(c).getScaledTouchSlop();
    }

    public void setListener(Listener l) {
        listener = l;
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent e) {
        switch (e.getAction()) {
            case MotionEvent.ACTION_DOWN:
                downX = e.getX();
                downY = e.getY();
                dragging = false;
                if (vt == null) vt = VelocityTracker.obtain();
                vt.clear();
                vt.addMovement(e);
                return false;
            case MotionEvent.ACTION_MOVE:
                float dx = e.getX() - downX, dy = e.getY() - downY;
                if (Math.abs(dx) > slop && Math.abs(dx) > Math.abs(dy) * 1.3f) {
                    dragging = true;
                    getParent().requestDisallowInterceptTouchEvent(true);
                    return true;
                }
                return false;
            default:
                return false;
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (vt == null) vt = VelocityTracker.obtain();
        vt.addMovement(e);
        float dx = e.getX() - downX;
        switch (e.getAction()) {
            case MotionEvent.ACTION_DOWN:
                downX = e.getX();
                return true;
            case MotionEvent.ACTION_MOVE:
                if (!dragging && Math.abs(dx) > slop) {
                    dragging = true;
                    getParent().requestDisallowInterceptTouchEvent(true);
                }
                if (dragging) {
                    front.setTranslationX(dx);
                    bgRight.setVisibility(dx > 0 ? VISIBLE : INVISIBLE);
                    bgLeft.setVisibility(dx < 0 ? VISIBLE : INVISIBLE);
                }
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                vt.computeCurrentVelocity(1000);
                float vx = vt.getXVelocity();
                vt.recycle();
                vt = null;
                boolean fling = Math.abs(vx) > 900 && Math.signum(vx) == Math.signum(dx);
                if (dragging && (Math.abs(dx) > getWidth() * 0.33f || fling)) dismiss(dx > 0);
                else settle();
                dragging = false;
                return true;
            default:
                return true;
        }
    }

    private void dismiss(final boolean right) {
        ObjectAnimator a = ObjectAnimator.ofFloat(front, "translationX", right ? getWidth() : -getWidth());
        a.setDuration(180);
        a.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                if (listener != null) listener.onSwiped(SwipeRow.this, right);
            }
        });
        a.start();
    }

    /** Vraća red na mesto (npr. posle "Poništi" ili kad akcija nije dozvoljena). */
    public void settle() {
        ObjectAnimator a = ObjectAnimator.ofFloat(front, "translationX", 0f);
        a.setDuration(160);
        a.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                bgRight.setVisibility(INVISIBLE);
                bgLeft.setVisibility(INVISIBLE);
            }
        });
        a.start();
    }
}
