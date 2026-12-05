package kr.ac.chungbuk.closet.ui;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

/**
 * Background of the red heroes without a season picture: CBNU Red with faint isotherm lines, the
 * contour lines of a weather map. It is the app's subject (temperature across the campus) drawn as
 * texture, so the plain screens still look like part of the same app as the illustrated ones.
 */
final class Isotherms extends Drawable {
    private static final int LINES = 7;

    private final Paint fill = new Paint();
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final float density;

    Isotherms(float density) {
        this.density = density;
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(1.2f * density);
        line.setColor(0x1FFFFFFF);
    }

    @Override protected void onBoundsChange(Rect bounds) {
        super.onBoundsChange(bounds);
        fill.setShader(new LinearGradient(0, bounds.top, 0, bounds.bottom,
                Palette.RED, 0xFFA31E4A, Shader.TileMode.CLAMP));
    }

    @Override public void draw(Canvas canvas) {
        Rect bounds = getBounds();
        canvas.drawRect(bounds, fill);
        float width = bounds.width();
        float height = bounds.height();
        // Concentric, slightly wobbling rings around a point off the top right, like a warm cell on a map.
        float cx = bounds.left + width * 0.86f;
        float cy = bounds.top + height * 0.18f;
        float gap = 26 * density;
        for (int i = 1; i <= LINES; i++) {
            float radius = gap * i * 1.15f;
            path.reset();
            int steps = 72;
            for (int k = 0; k <= steps; k++) {
                double angle = Math.PI * 2 * k / steps;
                double wobble = 1 + 0.07 * Math.sin(angle * 3 + i * 0.9) + 0.04 * Math.cos(angle * 5 - i);
                float x = (float) (cx + radius * 1.35 * wobble * Math.cos(angle));
                float y = (float) (cy + radius * wobble * Math.sin(angle));
                if (k == 0) {
                    path.moveTo(x, y);
                } else {
                    path.lineTo(x, y);
                }
            }
            path.close();
            line.setAlpha(Math.max(10, 40 - i * 4));
            canvas.drawPath(path, line);
        }
    }

    @Override public void setAlpha(int alpha) {
        fill.setAlpha(alpha);
        invalidateSelf();
    }

    @Override public void setColorFilter(ColorFilter colorFilter) {
        fill.setColorFilter(colorFilter);
        line.setColorFilter(colorFilter);
        invalidateSelf();
    }

    @SuppressWarnings("deprecation")
    @Override public int getOpacity() {
        return PixelFormat.OPAQUE;
    }
}
