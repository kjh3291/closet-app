package kr.ac.chungbuk.closet.home;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.View;

import kr.ac.chungbuk.closet.ui.Format;
import kr.ac.chungbuk.closet.ui.Palette;
import kr.ac.chungbuk.closet.ui.Ui;

import java.util.ArrayList;
import java.util.List;

/**
 * Draws sensor coordinates directly (no map SDK or key in the app). Markers show the temperature and are
 * colored by A5 state: FRESH, STALE, NO_DATA. Tap a marker to select it.
 */
public final class SensorMapView extends View {
    public static final class Sensor {
        public final String id;
        public final String name;
        public final double lat;
        public final double lng;
        public final Double temperatureC;
        public final String state;
        public final String measuredAt;

        public Sensor(String id, String name, double lat, double lng, Double temperatureC, String state,
                      String measuredAt) {
            this.id = id;
            this.name = name;
            this.lat = lat;
            this.lng = lng;
            this.temperatureC = temperatureC;
            this.state = state;
            this.measuredAt = measuredAt;
        }
    }

    public interface OnSelect {
        void onSelect(Sensor sensor);
    }

    private static final double MIN_SPAN_M = 300;
    private static final double METERS_PER_DEGREE_LAT = 110_540;
    private static final double METERS_PER_DEGREE_LNG = 111_320;

    private final List<Sensor> sensors = new ArrayList<>();
    private float[] xs = new float[0];
    private float[] ys = new float[0];
    private String[] tagLabels = new String[0];
    private float[] tagWidths = new float[0];
    private RectF[] placed = new RectF[0];
    private float tagHeight;
    private Double userLat;
    private Double userLng;
    private float userX;
    private float userY;
    private Sensor selected;
    private OnSelect listener;
    private double metersPerPixel = 1;

    private final Paint background = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint grid = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint marker = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint outline = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint markerText = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint label = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint halo = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint user = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint scale = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint border = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path frame = new Path();

    public SensorMapView(Context context) {
        super(context);
        background.setColor(0xFFF3F1EC);
        grid.setColor(0xFFE6E2DA);
        grid.setStrokeWidth(Ui.dp(context, 1));
        border.setStyle(Paint.Style.STROKE);
        border.setStrokeWidth(Math.max(1, Ui.dp(context, 1)));
        border.setColor(Palette.LINE);
        outline.setStyle(Paint.Style.STROKE);
        outline.setStrokeWidth(Ui.dp(context, 2));
        outline.setColor(Palette.WHITE);
        markerText.setColor(Palette.WHITE);
        markerText.setTypeface(Ui.numeric());
        markerText.setTextSize(Ui.dp(context, 13));
        markerText.setTextAlign(Paint.Align.CENTER);
        label.setColor(Palette.INK);
        label.setTextSize(Ui.dp(context, 11));
        label.setTextAlign(Paint.Align.CENTER);
        halo.set(label);
        halo.setStyle(Paint.Style.STROKE);
        halo.setStrokeWidth(Ui.dp(context, 3));
        halo.setColor(0xF2FFFFFF);
        user.setColor(0xFF1F6FA8);
        scale.setColor(Palette.MUTED);
        scale.setStrokeWidth(Ui.dp(context, 2));
        scale.setTextSize(Ui.dp(context, 10));
        setContentDescription("센서 지도");
    }

    public void setSensors(List<Sensor> values, Double latitude, Double longitude) {
        sensors.clear();
        sensors.addAll(values);
        userLat = latitude;
        userLng = longitude;
        if (selected != null) {
            Sensor keep = null;
            for (Sensor sensor : sensors) {
                if (sensor.id.equals(selected.id)) {
                    keep = sensor;
                }
            }
            selected = keep;
        }
        project();
        StringBuilder description = new StringBuilder("센서 지도, 센서 ").append(sensors.size()).append("곳");
        setContentDescription(description);
        invalidate();
    }

    public void setOnSelect(OnSelect value) {
        listener = value;
    }

    public void select(Sensor sensor) {
        selected = sensor;
        invalidate();
    }

    @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        float radius = Ui.dp(getContext(), 16);
        frame.reset();
        frame.addRoundRect(new RectF(0, 0, w, h), radius, radius, Path.Direction.CW);
        project();
    }

    private void project() {
        int count = sensors.size();
        xs = new float[count];
        ys = new float[count];
        tagLabels = new String[count];
        tagWidths = new float[count];
        placed = new RectF[count + 1]; // every tag plus the selected sensor's name
        placed[count] = new RectF();
        tagHeight = Ui.dp(getContext(), 24);
        for (int i = 0; i < count; i++) {
            Double value = sensors.get(i).temperatureC;
            tagLabels[i] = value == null ? "—" : Format.temp(value);
            tagWidths[i] = markerText.measureText(tagLabels[i]) + Ui.dp(getContext(), 16);
            placed[i] = new RectF();
        }
        int width = getWidth();
        int height = getHeight();
        if (count == 0 || width == 0 || height == 0) {
            return;
        }
        double minLat = Double.MAX_VALUE, maxLat = -Double.MAX_VALUE;
        double minLng = Double.MAX_VALUE, maxLng = -Double.MAX_VALUE;
        for (Sensor sensor : sensors) {
            minLat = Math.min(minLat, sensor.lat);
            maxLat = Math.max(maxLat, sensor.lat);
            minLng = Math.min(minLng, sensor.lng);
            maxLng = Math.max(maxLng, sensor.lng);
        }
        if (userLat != null && userLng != null) {
            double centerLat = (minLat + maxLat) / 2;
            double centerLng = (minLng + maxLng) / 2;
            // Include the user only when close to the sensors, so a far location does not shrink the map.
            if (NearbySensors.distanceM(centerLat, centerLng, userLat, userLng) < 3000) {
                minLat = Math.min(minLat, userLat);
                maxLat = Math.max(maxLat, userLat);
                minLng = Math.min(minLng, userLng);
                maxLng = Math.max(maxLng, userLng);
            }
        }
        double centerLat = (minLat + maxLat) / 2;
        double centerLng = (minLng + maxLng) / 2;
        double cos = Math.cos(Math.toRadians(centerLat));
        double spanX = Math.max(MIN_SPAN_M, (maxLng - minLng) * METERS_PER_DEGREE_LNG * cos);
        double spanY = Math.max(MIN_SPAN_M, (maxLat - minLat) * METERS_PER_DEGREE_LAT);
        float pad = Ui.dp(getContext(), 36);
        double pixelsPerMeter = Math.min((width - 2 * pad) / spanX, (height - 2 * pad) / spanY);
        metersPerPixel = 1 / pixelsPerMeter;
        for (int i = 0; i < count; i++) {
            Sensor sensor = sensors.get(i);
            xs[i] = (float) (width / 2.0 + (sensor.lng - centerLng) * METERS_PER_DEGREE_LNG * cos * pixelsPerMeter);
            ys[i] = (float) (height / 2.0 - (sensor.lat - centerLat) * METERS_PER_DEGREE_LAT * pixelsPerMeter);
        }
        if (userLat != null && userLng != null) {
            userX = (float) (width / 2.0 + (userLng - centerLng) * METERS_PER_DEGREE_LNG * cos * pixelsPerMeter);
            userY = (float) (height / 2.0 - (userLat - centerLat) * METERS_PER_DEGREE_LAT * pixelsPerMeter);
        }
    }

    static int stateColor(String state) {
        if ("FRESH".equals(state)) return Palette.FRESH;
        if ("STALE".equals(state)) return Palette.STALE;
        return Palette.NO_DATA;
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        canvas.save();
        canvas.clipPath(frame);
        canvas.drawPath(frame, background);
        float step = Ui.dp(getContext(), 48);
        for (float x = step; x < getWidth(); x += step) {
            canvas.drawLine(x, 0, x, getHeight(), grid);
        }
        for (float y = step; y < getHeight(); y += step) {
            canvas.drawLine(0, y, getWidth(), y, grid);
        }
        drawScale(canvas);

        if (userLat != null && userLng != null && userX >= 0 && userX <= getWidth()
                && userY >= 0 && userY <= getHeight()) {
            user.setAlpha(60);
            canvas.drawCircle(userX, userY, Ui.dp(getContext(), 14), user);
            user.setAlpha(255);
            canvas.drawCircle(userX, userY, Ui.dp(getContext(), 6), user);
            canvas.drawCircle(userX, userY, Ui.dp(getContext(), 6), outline);
        }

        int count = Math.min(sensors.size(), xs.length);
        int selectedIndex = -1;
        float dot = Ui.dp(getContext(), 6);
        // Every sensor gets a colored dot, so dense areas stay readable.
        for (int i = 0; i < count; i++) {
            Sensor sensor = sensors.get(i);
            if (selected != null && selected.id.equals(sensor.id)) {
                selectedIndex = i;
            }
            marker.setColor(stateColor(sensor.state));
            canvas.drawCircle(xs[i], ys[i], dot, marker);
            canvas.drawCircle(xs[i], ys[i], dot, outline);
        }
        // Temperature tags only where they do not cover another tag; the selected sensor goes first.
        boolean names = count <= 12;
        int placedCount = 0;
        for (int turn = -1; turn < count; turn++) {
            int i = turn < 0 ? selectedIndex : turn;
            if (i < 0 || (turn >= 0 && i == selectedIndex)) {
                continue;
            }
            boolean isSelected = i == selectedIndex;
            float top = ys[i] - tagHeight - dot;
            RectF tag = placed[placedCount];
            tag.set(xs[i] - tagWidths[i] / 2, top, xs[i] + tagWidths[i] / 2, top + tagHeight);
            if (!isSelected && overlaps(tag, placedCount)) {
                continue;
            }
            placedCount++;
            marker.setColor(stateColor(sensors.get(i).state));
            canvas.drawRoundRect(tag, tagHeight / 2, tagHeight / 2, marker);
            outline.setColor(isSelected ? Palette.INK : Palette.WHITE);
            canvas.drawRoundRect(tag, tagHeight / 2, tagHeight / 2, outline);
            outline.setColor(Palette.WHITE);
            canvas.drawText(tagLabels[i], tag.centerX(),
                    tag.centerY() - (markerText.descent() + markerText.ascent()) / 2, markerText);
            if (isSelected) {
                // Keep the selected sensor's name clear of the tags placed after it.
                float half = label.measureText(sensors.get(i).name) / 2 + Ui.dp(getContext(), 4);
                float nameTop = ys[i] + dot + Ui.dp(getContext(), 2);
                placed[placedCount++].set(xs[i] - half, nameTop, xs[i] + half, nameTop + Ui.dp(getContext(), 16));
            } else if (names) {
                drawName(canvas, i, dot);
            }
        }
        if (selectedIndex >= 0) {
            drawName(canvas, selectedIndex, dot); // last, so no tag covers it
        }
        canvas.restore();
        canvas.drawPath(frame, border);
    }

    private void drawName(Canvas canvas, int i, float dot) {
        float y = ys[i] + dot + Ui.dp(getContext(), 14);
        canvas.drawText(sensors.get(i).name, xs[i], y, halo);
        canvas.drawText(sensors.get(i).name, xs[i], y, label);
    }

    private boolean overlaps(RectF tag, int placedCount) {
        float gap = Ui.dp(getContext(), 2);
        for (int k = 0; k < placedCount; k++) {
            RectF other = placed[k];
            if (tag.left < other.right + gap && other.left < tag.right + gap
                    && tag.top < other.bottom + gap && other.top < tag.bottom + gap) {
                return true;
            }
        }
        return false;
    }

    private void drawScale(Canvas canvas) {
        double[] steps = {20, 50, 100, 200, 500, 1000, 2000};
        double target = Ui.dp(getContext(), 72) * metersPerPixel;
        double meters = steps[0];
        for (double candidate : steps) {
            if (candidate <= target) {
                meters = candidate;
            }
        }
        float length = (float) (meters / metersPerPixel);
        float left = Ui.dp(getContext(), 12);
        float bottom = getHeight() - Ui.dp(getContext(), 12);
        canvas.drawLine(left, bottom, left + length, bottom, scale);
        canvas.drawText(meters >= 1000 ? (int) (meters / 1000) + "km" : (int) meters + "m",
                left, bottom - Ui.dp(getContext(), 5), scale);
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        if (event.getAction() == MotionEvent.ACTION_DOWN) {
            return true;
        }
        if (event.getAction() == MotionEvent.ACTION_UP) {
            float best = Ui.dp(getContext(), 32);
            Sensor hit = null;
            for (int i = 0; i < sensors.size() && i < xs.length; i++) {
                float distance = (float) Math.hypot(event.getX() - xs[i], event.getY() - ys[i]);
                if (distance < best) {
                    best = distance;
                    hit = sensors.get(i);
                }
            }
            if (hit != null) {
                select(hit);
                if (listener != null) {
                    listener.onSelect(hit);
                }
            }
            performClick();
            return true;
        }
        return super.onTouchEvent(event);
    }

    @Override public boolean performClick() {
        return super.performClick();
    }
}
