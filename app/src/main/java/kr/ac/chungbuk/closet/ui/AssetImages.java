package kr.ac.chungbuk.closet.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.LruCache;

import java.io.IOException;
import java.io.InputStream;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/**
 * Loads images from app/src/main/assets. Clothes are assets/clothes/&lt;item_id&gt;.png, avatar base layers are
 * assets/avatar/&lt;layer&gt;.png (see docs/avatar-assets.md). Missing files return null and are skipped.
 */
public final class AssetImages {
    private static final LruCache<String, Bitmap> CACHE = new LruCache<String, Bitmap>(
            (int) Math.min(Runtime.getRuntime().maxMemory() / 6, 48L * 1024 * 1024)) {
        @Override protected int sizeOf(String key, Bitmap value) {
            return value.getByteCount();
        }
    };
    private static final Set<String> MISSING = Collections.synchronizedSet(new HashSet<>());

    private AssetImages() {}

    public static boolean isSafeId(String id) {
        return id != null && id.matches("[a-z0-9_]{1,64}");
    }

    public static Bitmap load(Context context, String path, boolean opaque) {
        Bitmap cached = CACHE.get(path);
        if (cached != null || MISSING.contains(path)) {
            return cached;
        }
        Bitmap bitmap = null;
        try (InputStream input = context.getAssets().open(path)) {
            BitmapFactory.Options options = new BitmapFactory.Options();
            if (opaque) {
                options.inPreferredConfig = Bitmap.Config.RGB_565;
            }
            bitmap = BitmapFactory.decodeStream(input, null, options);
        } catch (IOException ignored) {
            // Missing layer: skipped by the caller.
        }
        if (bitmap == null) {
            MISSING.add(path);
            return null;
        }
        CACHE.put(path, bitmap);
        return bitmap;
    }

    /** A smaller copy of an opaque image (every sampleSize-th pixel), for previews. */
    public static Bitmap sampled(Context context, String path, int sampleSize) {
        String key = path + "@" + sampleSize;
        Bitmap cached = CACHE.get(key);
        if (cached != null) {
            return cached;
        }
        Bitmap bitmap = null;
        try (InputStream input = context.getAssets().open(path)) {
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inPreferredConfig = Bitmap.Config.RGB_565;
            options.inSampleSize = sampleSize;
            bitmap = BitmapFactory.decodeStream(input, null, options);
        } catch (IOException ignored) {
            // Missing preview: the cell keeps its plain background.
        }
        if (bitmap != null) {
            CACHE.put(key, bitmap);
        }
        return bitmap;
    }

    public static Bitmap clothes(Context context, String itemId) {
        return isSafeId(itemId) ? load(context, "clothes/" + itemId + ".png", false) : null;
    }

    /** The clothes layer cropped to its visible pixels, for list cells. */
    public static Bitmap thumbnail(Context context, String itemId) {
        if (!isSafeId(itemId)) {
            return null;
        }
        String key = "thumbnail/" + itemId;
        Bitmap cached = CACHE.get(key);
        if (cached != null) {
            return cached;
        }
        Bitmap source = clothes(context, itemId);
        if (source == null) {
            return null;
        }
        int width = source.getWidth();
        int height = source.getHeight();
        int[] pixels = new int[width * height];
        source.getPixels(pixels, 0, width, 0, 0, width, height);
        int left = width, top = height, right = -1, bottom = -1;
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                if ((pixels[y * width + x] >>> 24) > 16) {
                    if (x < left) left = x;
                    if (x > right) right = x;
                    if (y < top) top = y;
                    if (y > bottom) bottom = y;
                }
            }
        }
        Bitmap cropped = right < left ? source
                : Bitmap.createBitmap(source, left, top, right - left + 1, bottom - top + 1);
        CACHE.put(key, cropped);
        return cropped;
    }
}
