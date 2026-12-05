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
 * colored by A5 state: FRESH, STALE, NO_DATA. Tap a marker to select it. Behind them, in pale colors, the
 * campus buildings and roads from {@link CampusMap} use the same projection, and the user's location shows
 * the {@link NearbySensors#RADIUS_M} collection range.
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
    // Projection set by project(): screen x = width / 2 + (lng - centerLng) * xPerDegree, likewise for y.
    private double centerLat;
    private double centerLng;
    private double xPerDegree;
    private double yPerDegree;

    private final CampusMap campus;
    private final Path[] campusPaths = new Path[CampusMap.BUILDING + 1];
    private final Paint[] campusPaints = new Paint[CampusMap.BUILDING + 1];
    private final Paint buildingEdge = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint campusLabel = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint campusHalo = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint credit = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint creditHalo = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final List<RectF> labelBoxes = new ArrayList<>();

    private final Paint background = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint grid = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint range = new Paint(Paint.ANTI_ALIAS_FLAG);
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
        range.setColor(0xFF1F6FA8);
        range.setStrokeWidth(Math.max(1, Ui.dp(context, 1)));

        campus = CampusMap.load(context);
        int[] colors = new int[CampusMap.BUILDING + 1];
        colors[CampusMap.GREEN] = 0xFFE4EBD9;
        colors[CampusMap.WATER] = 0xFFD8E5EE;
        colors[CampusMap.ROAD_MAIN] = 0xFFFFFFFF;
        colors[CampusMap.ROAD_STREET] = 0xFFFFFFFF;
        colors[CampusMap.ROAD_SERVICE] = 0xFFFBFAF7;
        colors[CampusMap.BUILDING] = 0xFFE4DFD5;
        for (int kind = 0; kind < campusPaths.length; kind++) {
            campusPaths[kind] = new Path();
            Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            paint.setColor(colors[kind]);
            if (isRoad(kind)) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeCap(Paint.Cap.ROUND);
                paint.setStrokeJoin(Paint.Join.ROUND);
            }
            campusPaints[kind] = paint;
        }
        buildingEdge.setStyle(Paint.Style.STROKE);
        buildingEdge.setStrokeWidth(Math.max(1, Ui.dp(context, 0.5f)));
        buildingEdge.setColor(0xFFD7D1C5);
        campusLabel.setColor(0xFF8F897F);
        campusLabel.setTextSize(Ui.dp(context, 10));
        campusLabel.setTextAlign(Paint.Align.CENTER);
        campusHalo.set(campusLabel);
        campusHalo.setStyle(Paint.Style.STROKE);
        campusHalo.setStrokeWidth(Ui.dp(context, 3));
        campusHalo.setColor(0xE6F3F1EC);
        credit.set(campusLabel);
        credit.setTextSize(Ui.dp(context, 9));
        credit.setTextAlign(Paint.Align.RIGHT);
        creditHalo.set(campusHalo);
        creditHalo.setTextSize(credit.getTextSize());
        creditHalo.setTextAlign(Paint.Align.RIGHT);
        setContentDescription("센서 지도");
    }

    private static boolean isRoad(int kind) {
        return kind == CampusMap.ROAD_MAIN || kind == CampusMap.ROAD_STREET || kind == CampusMap.ROAD_SERVICE;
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
        centerLat = (minLat + maxLat) / 2;
        centerLng = (minLng + maxLng) / 2;
        double cos = Math.cos(Math.toRadians(centerLat));
        double spanX = Math.max(MIN_SPAN_M, (maxLng - minLng) * METERS_PER_DEGREE_LNG * cos);
        double spanY = Math.max(MIN_SPAN_M, (maxLat - minLat) * METERS_PER_DEGREE_LAT);
        float pad = Ui.dp(getContext(), 36);
        double pixelsPerMeter = Math.min((width - 2 * pad) / spanX, (height - 2 * pad) / spanY);
        metersPerPixel = 1 / pixelsPerMeter;
        xPerDegree = METERS_PER_DEGREE_LNG * cos * pixelsPerMeter;
        yPerDegree = METERS_PER_DEGREE_LAT * pixelsPerMeter;
        for (int i = 0; i < count; i++) {
            Sensor sensor = sensors.get(i);
            xs[i] = x(sensor.lng);
            ys[i] = y(sensor.lat);
        }
        if (userLat != null && userLng != null) {
            userX = x(userLng);
            userY = y(userLat);
        }
        projectCampus(pixelsPerMeter);
    }

    private float x(double lng) {
        return (float) (getWidth() / 2.0 + (lng - centerLng) * xPerDegree);
    }

    private float y(double lat) {
        return (float) (getHeight() / 2.0 - (lat - centerLat) * yPerDegree);
    }

    /** Rebuilds the campus paths in screen pixels with the projection project() just set. */
    private void projectCampus(double pixelsPerMeter) {
        for (Path path : campusPaths) {
            path.reset();
        }
        if (campus == null) {
            return;
        }
        for (CampusMap.Shape shape : campus.shapes) {
            Path path = campusPaths[shape.kind];
            double[] p = shape.points;
            path.moveTo(x(p[1]), y(p[0]));
            for (int i = 2; i < p.length; i += 2) {
                path.lineTo(x(p[i + 1]), y(p[i]));
            }
            if (!isRoad(shape.kind)) {
                path.close();
            }
        }
        // Road widths follow the zoom in meters, but stay visible when zoomed out and thin when zoomed in.
        float min = Ui.dp(getContext(), 1);
        float max = Ui.dp(getContext(), 14);
        campusPaints[CampusMap.ROAD_MAIN].setStrokeWidth(clamp((float) (10 * pixelsPerMeter), min * 2, max));
        campusPaints[CampusMap.ROAD_STREET].setStrokeWidth(clamp((float) (6 * pixelsPerMeter), min * 1.5f, max));
        campusPaints[CampusMap.ROAD_SERVICE].setStrokeWidth(clamp((float) (4 * pixelsPerMeter), min, max));
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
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
        boolean drawn = campus != null && !sensors.isEmpty();
        if (drawn) {
            drawCampus(canvas);
        } else {
            float step = Ui.dp(getContext(), 48);
            for (float x = step; x < getWidth(); x += step) {
                canvas.drawLine(x, 0, x, getHeight(), grid);
            }
            for (float y = step; y < getHeight(); y += step) {
                canvas.drawLine(0, y, getWidth(), y, grid);
            }
        }
        drawScale(canvas);
        if (drawn) {
            drawCredit(canvas);
        }

        if (userLat != null && userLng != null && !sensors.isEmpty()) {
            // Sensors within this circle can be collected (A6 checks the same distance).
            float radius = (float) (NearbySensors.RADIUS_M / metersPerPixel);
            range.setStyle(Paint.Style.FILL);
            range.setAlpha(20);
            canvas.drawCircle(userX, userY, radius, range);
            range.setStyle(Paint.Style.STROKE);
            range.setAlpha(110);
            canvas.drawCircle(userX, userY, radius, range);
        }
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

    private void drawCampus(Canvas canvas) {
        canvas.drawPath(campusPaths[CampusMap.GREEN], campusPaints[CampusMap.GREEN]);
        canvas.drawPath(campusPaths[CampusMap.WATER], campusPaints[CampusMap.WATER]);
        canvas.drawPath(campusPaths[CampusMap.ROAD_SERVICE], campusPaints[CampusMap.ROAD_SERVICE]);
        canvas.drawPath(campusPaths[CampusMap.ROAD_STREET], campusPaints[CampusMap.ROAD_STREET]);
        canvas.drawPath(campusPaths[CampusMap.ROAD_MAIN], campusPaints[CampusMap.ROAD_MAIN]);
        canvas.drawPath(campusPaths[CampusMap.BUILDING], campusPaints[CampusMap.BUILDING]);
        canvas.drawPath(campusPaths[CampusMap.BUILDING], buildingEdge);
        // Main building names, skipping any that would be cut off at the edge or cover a sensor's tag and
        // name (drawn later, on top) or another building name.
        labelBoxes.clear();
        float half = Ui.dp(getContext(), 7);
        float gap = Ui.dp(getContext(), 4);
        float sensorHalf = Ui.dp(getContext(), 56);
        float dot = Ui.dp(getContext(), 6);
        for (int i = 0; i < Math.min(sensors.size(), xs.length); i++) {
            labelBoxes.add(new RectF(xs[i] - sensorHalf, ys[i] - tagHeight - dot,
                    xs[i] + sensorHalf, ys[i] + dot + Ui.dp(getContext(), 18)));
        }
        for (CampusMap.Label item : campus.labels) {
            float lx = x(item.lng);
            float ly = y(item.lat);
            float halfWidth = campusLabel.measureText(item.name) / 2;
            RectF box = new RectF(lx - halfWidth - gap, ly - half - gap, lx + halfWidth + gap, ly + half + gap);
            if (box.left < 0 || box.right > getWidth() || box.top < 0 || box.bottom > getHeight()) {
                continue;
            }
            boolean clear = true;
            for (RectF other : labelBoxes) {
                if (RectF.intersects(box, other)) {
                    clear = false;
                    break;
                }
            }
            if (!clear) {
                continue;
            }
            labelBoxes.add(box);
            float baseline = ly - (campusLabel.descent() + campusLabel.ascent()) / 2;
            canvas.drawText(item.name, lx, baseline, campusHalo);
            canvas.drawText(item.name, lx, baseline, campusLabel);
        }
    }

    private void drawCredit(Canvas canvas) {
        float right = getWidth() - Ui.dp(getContext(), 10);
        float bottom = getHeight() - Ui.dp(getContext(), 8);
        canvas.drawText(CampusMap.CREDIT, right, bottom, creditHalo);
        canvas.drawText(CampusMap.CREDIT, right, bottom, credit);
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
