package kr.ac.chungbuk.closet.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

/**
 * Rounded progress bar (collect reward, daily points). With {@link #setSegments} it is split into equal
 * steps, e.g. three 100P collections toward the 300P daily cap. The fill grows when the value changes.
 */
public final class ProgressLine extends View {
    private final Paint track = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private float fraction;
    private float shown;
    private int segments = 1;
    private ValueAnimator animator;

    public ProgressLine(Context context) {
        super(context);
        track.setColor(Palette.TRACK);
        fill.setColor(Palette.RED);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    /** Splits the bar into this many equal steps with a small gap between them. */
    public void setSegments(int count) {
        segments = Math.max(1, count);
        invalidate();
    }

    public void setColor(int color) {
        fill.setColor(color);
        invalidate();
    }

    public void setFraction(float value) {
        float target = Math.max(0f, Math.min(1f, value));
        if (target == fraction && animator == null) {
            shown = target;
            invalidate();
            return;
        }
        fraction = target;
        if (animator != null) {
            animator.cancel();
        }
        animator = ValueAnimator.ofFloat(shown, target);
        animator.setDuration(520);
        animator.setInterpolator(new DecelerateInterpolator(1.8f));
        animator.addUpdateListener(animation -> {
            shown = (float) animation.getAnimatedValue();
            invalidate();
        });
        animator.start();
    }

    @Override protected void onDetachedFromWindow() {
        if (animator != null) {
            animator.cancel();
        }
        super.onDetachedFromWindow();
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float height = getHeight();
        float radius = height / 2f;
        float gap = segments > 1 ? Ui.dp(getContext(), 3) : 0;
        float step = (getWidth() - gap * (segments - 1)) / segments;
        float filled = shown * segments;
        for (int i = 0; i < segments; i++) {
            float left = i * (step + gap);
            rect.set(left, 0, left + step, height);
            canvas.drawRoundRect(rect, radius, radius, track);
            float part = Math.max(0f, Math.min(1f, filled - i));
            if (part > 0) {
                rect.set(left, 0, left + Math.max(height, step * part), height);
                canvas.drawRoundRect(rect, radius, radius, fill);
            }
        }
    }
}
