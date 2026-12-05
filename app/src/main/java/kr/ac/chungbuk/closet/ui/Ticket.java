package kr.ac.chungbuk.closet.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.DashPathEffect;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

/**
 * Coupon-shaped background: a rounded card with two half-circle notches and a dashed tear line, like a
 * cafeteria meal ticket. Used for the rewards in U7 and the coupons in U8, so a coupon looks like one.
 */
public final class Ticket extends Drawable {
    /** Where the tear line runs. */
    public enum Tear {
        /** Vertical tear line at {@code split} px from the right edge (stub on the right). */
        END,
        /** Horizontal tear line at {@code split} px from the top edge (header on top). */
        TOP
    }

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dash = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path shape = new Path();
    private final Path cut = new Path();
    private final Path tearLine = new Path();
    private final RectF rect = new RectF();
    private final float radius;
    private final float notch;
    private final float split;
    private final float gap;
    private final Tear tear;

    public Ticket(Context context, int fillColor, int strokeColor, Tear tear, float splitDp) {
        this.radius = Ui.dp(context, 16);
        this.notch = Ui.dp(context, 9);
        this.split = Ui.dp(context, splitDp);
        this.gap = notch + Ui.dp(context, 4);
        this.tear = tear;
        fill.setColor(fillColor);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(Math.max(1, Ui.dp(context, 1)));
        stroke.setColor(strokeColor);
        dash.setStyle(Paint.Style.STROKE);
        dash.setStrokeWidth(Math.max(1, Ui.dp(context, 1.2f)));
        dash.setColor(strokeColor);
        dash.setPathEffect(new DashPathEffect(new float[]{Ui.dp(context, 4), Ui.dp(context, 4)}, 0));
    }

    @Override protected void onBoundsChange(Rect bounds) {
        super.onBoundsChange(bounds);
        float inset = stroke.getStrokeWidth() / 2f;
        rect.set(bounds.left + inset, bounds.top + inset, bounds.right - inset, bounds.bottom - inset);
        shape.reset();
        shape.addRoundRect(rect, radius, radius, Path.Direction.CW);
        cut.reset();
        if (tear == Tear.END) {
            float x = rect.right - split;
            cut.addCircle(x, rect.top, notch, Path.Direction.CW);
            cut.addCircle(x, rect.bottom, notch, Path.Direction.CW);
        } else {
            float y = rect.top + split;
            cut.addCircle(rect.left, y, notch, Path.Direction.CW);
            cut.addCircle(rect.right, y, notch, Path.Direction.CW);
        }
        shape.op(cut, Path.Op.DIFFERENCE);
        tearLine.reset();
        if (tear == Tear.END) {
            float x = rect.right - split;
            tearLine.moveTo(x, rect.top + gap);
            tearLine.lineTo(x, rect.bottom - gap);
        } else {
            float y = rect.top + split;
            tearLine.moveTo(rect.left + gap, y);
            tearLine.lineTo(rect.right - gap, y);
        }
    }

    @Override public void draw(Canvas canvas) {
        canvas.drawPath(shape, fill);
        canvas.drawPath(shape, stroke);
        canvas.drawPath(tearLine, dash);
    }

    @Override public void getOutline(Outline outline) {
        Rect bounds = getBounds();
        outline.setRoundRect(bounds, radius);
        outline.setAlpha(0f);
    }

    @Override public void setAlpha(int alpha) {
        fill.setAlpha(alpha);
        invalidateSelf();
    }

    @Override public void setColorFilter(ColorFilter colorFilter) {
        fill.setColorFilter(colorFilter);
        invalidateSelf();
    }

    @SuppressWarnings("deprecation")
    @Override public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
