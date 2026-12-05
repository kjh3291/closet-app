package kr.ac.chungbuk.closet.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.view.View;

import kr.ac.chungbuk.closet.closet.Clothes;

import java.util.Map;

/**
 * Avatar made of 600x723 transparent PNG layers, drawn back to front:
 * body → bottom → top → outer → scarf → hands → face → hat. Layers without an image are skipped.
 * The body, hands and face come from assets/avatar/, clothes from assets/clothes/&lt;item_id&gt;.png.
 */
public final class AvatarView extends View {
    public static final int WIDTH = 600;
    public static final int HEIGHT = 723;
    public static final String[] LAYERS = {"body", "bottom", "top", "outer", "scarf", "hands", "face", "hat"};

    private final String[] paths = new String[LAYERS.length];
    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
    private final Rect source = new Rect();
    private final RectF target = new RectF();

    public AvatarView(Context context) {
        super(context);
        paths[index("body")] = "avatar/body.png";
        paths[index("hands")] = "avatar/hands.png";
        paths[index("face")] = "avatar/face.png";
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
    }

    /** slot (OUTER/TOP/BOTTOM/ACC) → item_id; null or missing values leave the layer empty. */
    public void setOutfit(Map<String, String> wearing) {
        for (String layer : new String[]{"bottom", "top", "outer", "scarf", "hat"}) {
            paths[index(layer)] = null;
        }
        StringBuilder description = new StringBuilder();
        for (Map.Entry<String, String> entry : wearing.entrySet()) {
            String itemId = entry.getValue();
            if (!AssetImages.isSafeId(itemId)) {
                continue;
            }
            paths[index(Clothes.layerFor(entry.getKey(), itemId))] = "clothes/" + itemId + ".png";
            Clothes.Item item = Clothes.find(itemId);
            if (item != null) {
                description.append(description.length() == 0 ? "" : ", ").append(item.name);
            }
        }
        setContentDescription(description.length() == 0 ? "아바타" : description + "을(를) 입은 아바타");
        invalidate();
    }

    private static int index(String layer) {
        for (int i = 0; i < LAYERS.length; i++) {
            if (LAYERS[i].equals(layer)) {
                return i;
            }
        }
        throw new IllegalArgumentException(layer);
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int width = getWidth() - getPaddingLeft() - getPaddingRight();
        int height = getHeight() - getPaddingTop() - getPaddingBottom();
        if (width <= 0 || height <= 0) {
            return;
        }
        float scale = Math.min(width / (float) WIDTH, height / (float) HEIGHT);
        float drawWidth = WIDTH * scale;
        float drawHeight = HEIGHT * scale;
        float left = getPaddingLeft() + (width - drawWidth) / 2f;
        float top = getPaddingTop() + height - drawHeight;
        target.set(left, top, left + drawWidth, top + drawHeight);
        for (String path : paths) {
            if (path == null) {
                continue;
            }
            Bitmap layer = AssetImages.load(getContext(), path, false);
            if (layer != null) {
                source.set(0, 0, layer.getWidth(), layer.getHeight());
                canvas.drawBitmap(layer, source, target, paint);
            }
        }
    }
}
