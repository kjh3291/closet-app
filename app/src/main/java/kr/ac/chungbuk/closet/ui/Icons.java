package kr.ac.chungbuk.closet.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

/** Line icons drawn on a 24-unit grid, so the app needs no icon library. */
public final class Icons extends Drawable {
    public enum Type {
        HOME, MAP, SHIRT, COINS, GEAR, PIN, LOCK, GIFT, IMAGE, CHECK, ALERT, SIGNAL, TICKET,
        CHEVRON, SNOW, SUN, PLUS, MINUS, CHAT, LIST
    }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path;
    private final int size;

    public Icons(Type type, int color, int sizePx) {
        this.size = sizePx;
        this.path = pathFor(type);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.9f);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setColor(color);
    }

    public static Icons of(Context context, Type type, int color, int sizeDp) {
        Icons icon = new Icons(type, color, Ui.dp(context, sizeDp));
        icon.setBounds(0, 0, icon.size, icon.size);
        return icon;
    }

    @Override public void draw(Canvas canvas) {
        Rect bounds = getBounds();
        float scale = Math.min(bounds.width(), bounds.height()) / 24f;
        canvas.save();
        canvas.translate(bounds.left + (bounds.width() - 24 * scale) / 2f,
                bounds.top + (bounds.height() - 24 * scale) / 2f);
        canvas.scale(scale, scale);
        canvas.drawPath(path, paint);
        canvas.restore();
    }

    @Override public int getIntrinsicWidth() {
        return size;
    }

    @Override public int getIntrinsicHeight() {
        return size;
    }

    @Override public void setAlpha(int alpha) {
        paint.setAlpha(alpha);
        invalidateSelf();
    }

    @Override public void setColorFilter(ColorFilter colorFilter) {
        paint.setColorFilter(colorFilter);
        invalidateSelf();
    }

    @SuppressWarnings("deprecation")
    @Override public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }

    private static Path pathFor(Type type) {
        Path p = new Path();
        switch (type) {
            case HOME:
                p.moveTo(3, 10);
                p.lineTo(12, 3);
                p.lineTo(21, 10);
                p.lineTo(21, 21);
                p.lineTo(3, 21);
                p.close();
                p.moveTo(9.5f, 21);
                p.lineTo(9.5f, 14);
                p.lineTo(14.5f, 14);
                p.lineTo(14.5f, 21);
                break;
            case MAP:
                p.moveTo(3, 6);
                p.lineTo(9, 3);
                p.lineTo(15, 6);
                p.lineTo(21, 3);
                p.lineTo(21, 18);
                p.lineTo(15, 21);
                p.lineTo(9, 18);
                p.lineTo(3, 21);
                p.close();
                p.moveTo(9, 3);
                p.lineTo(9, 18);
                p.moveTo(15, 6);
                p.lineTo(15, 21);
                break;
            case SHIRT:
                p.moveTo(8, 3);
                p.quadTo(12, 7, 16, 3);
                p.lineTo(20.5f, 4.5f);
                p.lineTo(22, 10);
                p.lineTo(18, 10.5f);
                p.lineTo(18, 21);
                p.lineTo(6, 21);
                p.lineTo(6, 10.5f);
                p.lineTo(2, 10);
                p.lineTo(3.5f, 4.5f);
                p.close();
                break;
            case COINS:
                p.addCircle(9, 9, 6, Path.Direction.CW);
                p.arcTo(new RectF(10, 10, 21, 21), -75, 270, true);
                p.moveTo(7.5f, 7);
                p.lineTo(9, 6);
                p.lineTo(9, 12);
                break;
            case GEAR:
                p.addCircle(12, 12, 3, Path.Direction.CW);
                p.addCircle(12, 12, 7, Path.Direction.CW);
                for (int k = 0; k < 8; k++) {
                    double angle = Math.PI / 4 * k;
                    p.moveTo((float) (12 + 7 * Math.cos(angle)), (float) (12 + 7 * Math.sin(angle)));
                    p.lineTo((float) (12 + 10 * Math.cos(angle)), (float) (12 + 10 * Math.sin(angle)));
                }
                break;
            case PIN:
                p.arcTo(new RectF(5, 2, 19, 16), 150, 240, true);
                p.lineTo(12, 22);
                p.close();
                p.addCircle(12, 9, 2.5f, Path.Direction.CW);
                break;
            case LOCK:
                p.addRoundRect(new RectF(5, 11, 19, 21), 2, 2, Path.Direction.CW);
                p.moveTo(8, 11);
                p.lineTo(8, 8);
                p.arcTo(new RectF(8, 4, 16, 12), 180, 180, false);
                p.lineTo(16, 11);
                break;
            case GIFT:
                p.addRoundRect(new RectF(3, 8, 21, 12), 1, 1, Path.Direction.CW);
                p.moveTo(5, 12);
                p.lineTo(5, 21);
                p.lineTo(19, 21);
                p.lineTo(19, 12);
                p.moveTo(12, 8);
                p.lineTo(12, 21);
                p.moveTo(12, 8);
                p.cubicTo(10, 3, 5, 4, 7.5f, 8);
                p.moveTo(12, 8);
                p.cubicTo(14, 3, 19, 4, 16.5f, 8);
                break;
            case IMAGE:
                p.addRoundRect(new RectF(3, 4, 21, 20), 2, 2, Path.Direction.CW);
                p.addCircle(9, 10, 2, Path.Direction.CW);
                p.moveTo(21, 16);
                p.lineTo(16, 11);
                p.lineTo(5, 20);
                break;
            case CHECK:
                p.moveTo(5, 12.5f);
                p.lineTo(10, 17);
                p.lineTo(19, 7);
                break;
            case ALERT:
                p.addCircle(12, 12, 9, Path.Direction.CW);
                p.moveTo(12, 7.5f);
                p.lineTo(12, 12.5f);
                p.moveTo(12, 16.2f);
                p.lineTo(12, 16.4f);
                break;
            case SIGNAL:
                p.moveTo(7, 7);
                p.lineTo(17, 17);
                p.lineTo(12, 22);
                p.lineTo(12, 2);
                p.lineTo(17, 7);
                p.lineTo(7, 17);
                break;
            case TICKET:
                p.addRoundRect(new RectF(3, 6, 21, 18), 2, 2, Path.Direction.CW);
                p.moveTo(15, 6);
                p.lineTo(15, 8);
                p.moveTo(15, 11);
                p.lineTo(15, 13);
                p.moveTo(15, 16);
                p.lineTo(15, 18);
                break;
            case CHEVRON:
                p.moveTo(9, 5);
                p.lineTo(16, 12);
                p.lineTo(9, 19);
                break;
            case SNOW:
                for (int k = 0; k < 3; k++) {
                    double angle = Math.PI / 3 * k + Math.PI / 2;
                    float dx = (float) (9 * Math.cos(angle));
                    float dy = (float) (9 * Math.sin(angle));
                    p.moveTo(12 - dx, 12 - dy);
                    p.lineTo(12 + dx, 12 + dy);
                }
                for (int k = 0; k < 6; k++) {
                    double angle = Math.PI / 3 * k + Math.PI / 2;
                    float baseX = (float) (12 + 5.5 * Math.cos(angle));
                    float baseY = (float) (12 + 5.5 * Math.sin(angle));
                    for (int side = -1; side <= 1; side += 2) {
                        double branch = angle + side * 0.6;
                        p.moveTo(baseX, baseY);
                        p.lineTo((float) (12 + 8.2 * Math.cos(branch)), (float) (12 + 8.2 * Math.sin(branch)));
                    }
                }
                break;
            case SUN:
                p.addCircle(12, 12, 4, Path.Direction.CW);
                for (int k = 0; k < 8; k++) {
                    double angle = Math.PI / 4 * k;
                    p.moveTo((float) (12 + 7 * Math.cos(angle)), (float) (12 + 7 * Math.sin(angle)));
                    p.lineTo((float) (12 + 9.5 * Math.cos(angle)), (float) (12 + 9.5 * Math.sin(angle)));
                }
                break;
            case PLUS:
                p.moveTo(12, 6);
                p.lineTo(12, 18);
                p.moveTo(6, 12);
                p.lineTo(18, 12);
                break;
            case MINUS:
                p.moveTo(6, 12);
                p.lineTo(18, 12);
                break;
            case CHAT:
                p.moveTo(4, 5);
                p.lineTo(20, 5);
                p.lineTo(20, 16);
                p.lineTo(11, 16);
                p.lineTo(6.5f, 20);
                p.lineTo(6.5f, 16);
                p.lineTo(4, 16);
                p.close();
                break;
            case LIST:
                p.moveTo(9, 7);
                p.lineTo(20, 7);
                p.moveTo(9, 12);
                p.lineTo(20, 12);
                p.moveTo(9, 17);
                p.lineTo(20, 17);
                p.moveTo(4.5f, 7);
                p.lineTo(4.6f, 7);
                p.moveTo(4.5f, 12);
                p.lineTo(4.6f, 12);
                p.moveTo(4.5f, 17);
                p.lineTo(4.6f, 17);
                break;
            default:
                break;
        }
        return p;
    }
}
