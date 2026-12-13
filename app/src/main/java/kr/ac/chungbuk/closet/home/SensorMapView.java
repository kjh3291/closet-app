package kr.ac.chungbuk.closet.home;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.os.Bundle;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewParent;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityManager;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityNodeProvider;
import android.widget.Button;

import kr.ac.chungbuk.closet.ui.Format;
import kr.ac.chungbuk.closet.ui.Icons;
import kr.ac.chungbuk.closet.ui.Palette;
import kr.ac.chungbuk.closet.ui.Ui;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Draws sensor coordinates directly (no map SDK or key in the app). Markers show the temperature and are
 * colored by A5 state: FRESH, STALE, NO_DATA. Tap a marker to select it. Behind them, in pale colors, the
 * campus buildings and roads from {@link CampusMap} use the same projection, and the user's location shows
 * the {@link NearbySensors#RADIUS_M} collection range.
 *
 * <p>The map opens fitted to the sensors. Pinch or the +/− buttons zoom, a drag pans (once zoomed, or
 * sideways so the page still scrolls), the location button centers on the user, and a double tap on an
 * empty spot or zooming all the way out returns to the fitted view. Panning keeps the view over the campus.
 *
 * <p>The campus paths are built once per sensor set in meters and drawn through a canvas transform, so a
 * pinch or drag only changes a few numbers instead of rebuilding thousands of points per touch event.
 *
 * <p>{@link #setMultiSelect} turns a tap into choosing or un-choosing the marker (the 자주 가는 곳 screen):
 * chosen markers get a red ring and a checked tag, and TalkBack reads them as "4번, 선택됨". Without it
 * (the map tab) a tap selects one sensor, as before.
 *
 * <p>TalkBack reaches the +/−, location buttons and every marker on screen as separate buttons through an
 * {@link AccessibilityNodeProvider} (the framework class; the app uses no AndroidX).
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

    /** The chosen sensor ids, in the order they were chosen, after a tap changed them. */
    public interface OnChosen {
        void onChosen(List<String> ids);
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
    private Double userLat;
    private Double userLng;
    private float userX;
    private float userY;
    private Sensor selected;
    private OnSelect listener;
    /** Multi-select mode only: the chosen sensor ids, in the order they were chosen. */
    private final Set<String> chosen = new LinkedHashSet<>();
    private boolean multiSelect;
    private OnChosen chosenListener;
    private double metersPerPixel = 1;
    // Projection set by reproject(): screen x = width / 2 + (lng - centerLng) * xPerDegree, likewise for y.
    private double centerLat;
    private double centerLng;
    private double xPerDegree;
    private double yPerDegree;
    private double pixelsPerMeter = 1;
    /** Set by project() for the sensor set: the fitted center, its longitude scale and its pixels per meter. */
    private double fitLat;
    private double fitLng;
    private double cos = 1;
    private double fittedPixelsPerMeter = 1;

    private static final float MAX_ZOOM = 6f;
    private static final float ZOOM_STEP = 1.6f;
    /**
     * Zooms this close to 1 count as the fitted view. Two − taps after two + taps give 1.0000001 in float,
     * which used to leave the map "zoomed in" so it kept the page from scrolling.
     */
    private static final float FITTED_SNAP = 1.02f;
    /** Zoom on top of the fitted view (1 = fitted) and the center the user moved to (null = fitted center). */
    private float zoom = 1f;
    private Double focusLat;
    private Double focusLng;
    private final ScaleGestureDetector scaler;
    private final int touchSlop;
    private float downX;
    private float downY;
    private float lastX;
    private float lastY;
    private boolean dragging;
    private boolean pinched;
    private boolean resyncDrag;
    /** An up-down drag on the unzoomed map belongs to the page, so the map ignores it. */
    private boolean leftToPage;
    private long lastTapAt;
    private float lastTapX;
    private float lastTapY;
    private final RectF zoomInBox = new RectF();
    private final RectF zoomOutBox = new RectF();
    private final RectF locateBox = new RectF();
    private final Paint button = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint buttonEdge = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Icons plusIcon;
    private final Icons minusIcon;
    private final Icons minusIdleIcon;
    private final Icons locateIcon;
    /** Where the map may be panned: the campus data, or the sensors when it is missing. */
    private double boundSouth = -90;
    private double boundNorth = 90;
    private double boundWest = -180;
    private double boundEast = 180;

    private final CampusMap campus;
    /** Campus shapes in meters east (x) and south (y) of the fitted center; see buildCampus(). */
    private final Path[] campusPaths = new Path[CampusMap.BUILDING + 1];
    private final Paint[] campusPaints = new Paint[CampusMap.BUILDING + 1];
    private final Paint buildingEdge = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint campusLabel = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint campusHalo = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint credit = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint creditHalo = new Paint(Paint.ANTI_ALIAS_FLAG);
    /** Half the width of each campus label, measured once. */
    private final float[] labelHalfWidths;
    /** Boxes the campus labels must stay clear of, reused every frame. */
    private RectF[] labelBoxes = new RectF[0];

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
    private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint badge = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Icons checkIcon;
    private final Path frame = new Path();

    // Sizes in pixels, worked out once instead of on every frame.
    private final float dot;
    private final float tagHeight;
    private final float tagPadding;
    private final float fitPad;
    private final float buttonSlop;
    private final float hitRadius;
    private final float doubleTapRadius;
    private final float buildingEdgePx;
    private final float roadMinPx;
    private final float roadMaxPx;

    private final AccessibilityManager accessibility;
    private MapNodes nodes;

    public SensorMapView(Context context) {
        super(context);
        dot = Ui.dp(context, 6);
        tagHeight = Ui.dp(context, 24);
        tagPadding = Ui.dp(context, 16);
        fitPad = Ui.dp(context, 36);
        buttonSlop = Ui.dp(context, 6);
        hitRadius = Ui.dp(context, 32);
        doubleTapRadius = Ui.dp(context, 40);
        buildingEdgePx = Math.max(1, Ui.dp(context, 0.5f));
        roadMinPx = Ui.dp(context, 1);
        roadMaxPx = Ui.dp(context, 14);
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
        ring.setStyle(Paint.Style.STROKE);
        ring.setStrokeWidth(Ui.dp(context, 2.5f));
        ring.setColor(Palette.RED);
        badge.setColor(Palette.RED);
        checkIcon = Icons.of(context, Icons.Type.CHECK, Palette.WHITE, 10);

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
        button.setColor(0xF7FFFFFF);
        buttonEdge.setStyle(Paint.Style.STROKE);
        buttonEdge.setStrokeWidth(Math.max(1, Ui.dp(context, 1)));
        buttonEdge.setColor(Palette.LINE);
        plusIcon = Icons.of(context, Icons.Type.PLUS, Palette.INK, 18);
        minusIcon = Icons.of(context, Icons.Type.MINUS, Palette.INK, 18);
        minusIdleIcon = Icons.of(context, Icons.Type.MINUS, 0xFFC9C4BB, 18);
        locateIcon = Icons.of(context, Icons.Type.PIN, 0xFF1F6FA8, 18);
        if (campus != null) {
            setBoundsFromCampus();
            labelHalfWidths = new float[campus.labels.size()];
            for (int i = 0; i < labelHalfWidths.length; i++) {
                labelHalfWidths[i] = campusLabel.measureText(campus.labels.get(i).name) / 2;
            }
        } else {
            labelHalfWidths = new float[0];
        }
        touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
        scaler = new ScaleGestureDetector(context, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override public boolean onScaleBegin(ScaleGestureDetector detector) {
                pinched = true;
                getParent().requestDisallowInterceptTouchEvent(true);
                return true;
            }

            @Override public boolean onScale(ScaleGestureDetector detector) {
                zoomAround(detector.getFocusX(), detector.getFocusY(), zoom * detector.getScaleFactor());
                return true;
            }
        });
        accessibility = (AccessibilityManager) context.getSystemService(Context.ACCESSIBILITY_SERVICE);
        setContentDescription("센서 지도");
    }

    private void setBoundsFromCampus() {
        boundSouth = campus.south;
        boundNorth = campus.north;
        boundWest = campus.west;
        boundEast = campus.east;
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
        describe();
        changed();
    }

    private void describe() {
        setContentDescription("센서 지도, 센서 " + sensors.size() + "곳"
                + (multiSelect ? ", " + chosen.size() + "곳 고름" : ""));
    }

    /**
     * Multi-select (자주 가는 곳): a marker tap toggles it in {@link #chosen()} and tells {@code listener}.
     * The single selection and {@link OnSelect} are not used then.
     */
    public void setMultiSelect(OnChosen listener) {
        multiSelect = true;
        chosenListener = listener;
        describe();
    }

    /** Replaces the chosen sensors (a preselection, or a chip removed below the map). */
    public void setChosen(Collection<String> ids) {
        chosen.clear();
        if (ids != null) {
            chosen.addAll(ids);
        }
        describe();
        changed();
    }

    /** The chosen sensor ids, in the order they were chosen. */
    public List<String> chosen() {
        return new ArrayList<>(chosen);
    }

    /** At most this many chosen sensors: A18 answers 400 INVALID_FIELD for more than 64. */
    public static final int MAX_CHOSEN = 64;

    /**
     * Adds the id when it is not chosen, removes it when it is. Returns whether it is chosen now. A new id
     * beyond {@link #MAX_CHOSEN} is ignored (not chosen).
     */
    static boolean toggle(Set<String> ids, String id) {
        if (ids.remove(id)) {
            return false;
        }
        if (ids.size() >= MAX_CHOSEN) {
            return false;
        }
        ids.add(id);
        return true;
    }

    private boolean isChosen(Sensor sensor) {
        return multiSelect && chosen.contains(sensor.id);
    }

    /**
     * Moves the user's dot without touching the sensors. While the map shows its fitted view it fits
     * again so a user near the sensors stays in it; once zoomed or moved by hand it keeps that view.
     */
    public void setUser(Double latitude, Double longitude) {
        userLat = latitude;
        userLng = longitude;
        if (focusLat == null && zoom == 1f) {
            project();
        } else {
            reproject();
        }
        changed();
    }

    public void setOnSelect(OnSelect value) {
        listener = value;
    }

    public void select(Sensor sensor) {
        selected = sensor;
        // Picked from the list while zoomed in: bring it into view.
        if (sensor != null && xPerDegree != 0) {
            float sx = x(sensor.lng);
            float sy = y(sensor.lat);
            if (sx < 0 || sx > getWidth() || sy < 0 || sy > getHeight()) {
                focusLat = sensor.lat;
                focusLng = sensor.lng;
                clampFocus();
                reproject();
            }
        }
        changed();
    }

    /** True once the user zoomed or moved the map away from the fitted view. */
    private boolean moved() {
        return zoom > 1f || focusLat != null;
    }

    private void resetView() {
        zoom = 1f;
        focusLat = null;
        focusLng = null;
        reproject();
        invalidate();
    }

    /**
     * Zooms to the given level, keeping the place under (fx, fy) where it is. Reaching the fitted zoom
     * returns to the fitted view, as the − button does, so the map does not stay "moved" at zoom 1.
     */
    private void zoomAround(float fx, float fy, float target) {
        if (xPerDegree == 0) {
            return;
        }
        float next = Math.min(MAX_ZOOM, target);
        if (next < FITTED_SNAP) {
            if (moved()) {
                resetView();
            }
            return;
        }
        if (next == zoom) {
            return;
        }
        double lng = centerLng + (fx - getWidth() / 2.0) / xPerDegree;
        double lat = centerLat - (fy - getHeight() / 2.0) / yPerDegree;
        double ratio = next / zoom;
        zoom = next;
        focusLng = lng - (fx - getWidth() / 2.0) / (xPerDegree * ratio);
        focusLat = lat + (fy - getHeight() / 2.0) / (yPerDegree * ratio);
        clampFocus();
        reproject();
        invalidate();
    }

    private void panBy(float dx, float dy) {
        if (xPerDegree == 0) {
            return;
        }
        focusLng = centerLng - dx / xPerDegree;
        focusLat = centerLat + dy / yPerDegree;
        clampFocus();
        reproject();
        invalidate();
    }

    /**
     * Keeps the view over the campus: its edges may not pass the campus edges, so a pan never leaves half
     * the map blank. When the view is wider (or taller) than the campus, the campus stays wholly in view.
     */
    private void clampFocus() {
        if (focusLat == null || focusLng == null) {
            return;
        }
        double ppm = fittedPixelsPerMeter * zoom;
        double halfLng = getWidth() == 0 ? 0 : getWidth() / 2.0 / (METERS_PER_DEGREE_LNG * cos * ppm);
        double halfLat = getHeight() == 0 ? 0 : getHeight() / 2.0 / (METERS_PER_DEGREE_LAT * ppm);
        focusLng = clampBetween(focusLng, boundWest + halfLng, boundEast - halfLng);
        focusLat = clampBetween(focusLat, boundSouth + halfLat, boundNorth - halfLat);
    }

    /** Clamps value to the range between a and b, whichever is smaller. */
    static double clampBetween(double value, double a, double b) {
        return Math.max(Math.min(a, b), Math.min(Math.max(a, b), value));
    }

    /** The location button shows only when the user is somewhere the map can be moved to. */
    private boolean canLocate() {
        return userLat != null && userLng != null && userLat >= boundSouth && userLat <= boundNorth
                && userLng >= boundWest && userLng <= boundEast;
    }

    /** Centers on the user, close enough that the collection circle fills most of the map. */
    private void locate() {
        if (!canLocate()) {
            return;
        }
        double span = NearbySensors.RADIUS_M * 2.6;
        double wanted = Math.min((getWidth() - 2 * fitPad) / span, (getHeight() - 2 * fitPad) / span);
        float level = (float) (wanted / fittedPixelsPerMeter);
        zoom = level < FITTED_SNAP ? 1f : Math.min(MAX_ZOOM, level);
        focusLat = userLat;
        focusLng = userLng;
        reproject();
        invalidate();
    }

    @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        float radius = Ui.dp(getContext(), 16);
        frame.reset();
        frame.addRoundRect(new RectF(0, 0, w, h), radius, radius, Path.Direction.CW);
        float size = Ui.dp(getContext(), 36);
        float margin = Ui.dp(getContext(), 10);
        float gap = Ui.dp(getContext(), 6);
        zoomInBox.set(w - margin - size, margin, w - margin, margin + size);
        zoomOutBox.set(zoomInBox.left, zoomInBox.bottom + gap, zoomInBox.right, zoomInBox.bottom + gap + size);
        locateBox.set(zoomInBox.left, zoomOutBox.bottom + gap, zoomInBox.right, zoomOutBox.bottom + gap + size);
        project();
    }

    /**
     * Fits the map to the sensors (and the user when near them) and builds what depends only on the
     * sensor set and the view size: the tag texts and the campus paths. Zoom and pan use reproject().
     */
    private void project() {
        int count = sensors.size();
        xs = new float[count];
        ys = new float[count];
        tagLabels = new String[count];
        tagWidths = new float[count];
        placed = new RectF[count + 1]; // every tag plus the selected sensor's name
        placed[count] = new RectF();
        for (int i = 0; i < count; i++) {
            Double value = sensors.get(i).temperatureC;
            tagLabels[i] = value == null ? "—" : Format.temp(value);
            tagWidths[i] = markerText.measureText(tagLabels[i]) + tagPadding;
            placed[i] = new RectF();
        }
        labelBoxes = new RectF[1 + count + labelHalfWidths.length]; // buttons, sensors, campus labels
        for (int i = 0; i < labelBoxes.length; i++) {
            labelBoxes[i] = new RectF();
        }
        int width = getWidth();
        int height = getHeight();
        if (count == 0 || width == 0 || height == 0) {
            xPerDegree = 0;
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
            double middleLat = (minLat + maxLat) / 2;
            double middleLng = (minLng + maxLng) / 2;
            // Include the user only when close to the sensors, so a far location does not shrink the map.
            if (NearbySensors.distanceM(middleLat, middleLng, userLat, userLng) < 3000) {
                minLat = Math.min(minLat, userLat);
                maxLat = Math.max(maxLat, userLat);
                minLng = Math.min(minLng, userLng);
                maxLng = Math.max(maxLng, userLng);
            }
        }
        fitLat = (minLat + maxLat) / 2;
        fitLng = (minLng + maxLng) / 2;
        cos = Math.cos(Math.toRadians(fitLat));
        double spanX = Math.max(MIN_SPAN_M, (maxLng - minLng) * METERS_PER_DEGREE_LNG * cos);
        double spanY = Math.max(MIN_SPAN_M, (maxLat - minLat) * METERS_PER_DEGREE_LAT);
        fittedPixelsPerMeter = Math.min((width - 2 * fitPad) / spanX, (height - 2 * fitPad) / spanY);
        // Pan over the campus buildings and always over every sensor (and the user when near them).
        boundSouth = campus == null ? minLat : Math.min(campus.south, minLat);
        boundNorth = campus == null ? maxLat : Math.max(campus.north, maxLat);
        boundWest = campus == null ? minLng : Math.min(campus.west, minLng);
        boundEast = campus == null ? maxLng : Math.max(campus.east, maxLng);
        buildCampus();
        clampFocus(); // the view size may have changed under a moved map
        reproject();
    }

    /** Applies the zoom and the center the user moved to: only numbers and the sensor positions change. */
    private void reproject() {
        if (fittedPixelsPerMeter <= 0 || getWidth() == 0 || sensors.isEmpty()) {
            return;
        }
        centerLat = focusLat != null ? focusLat : fitLat;
        centerLng = focusLng != null ? focusLng : fitLng;
        pixelsPerMeter = fittedPixelsPerMeter * zoom;
        metersPerPixel = 1 / pixelsPerMeter;
        xPerDegree = METERS_PER_DEGREE_LNG * cos * pixelsPerMeter;
        yPerDegree = METERS_PER_DEGREE_LAT * pixelsPerMeter;
        for (int i = 0; i < xs.length && i < sensors.size(); i++) {
            Sensor sensor = sensors.get(i);
            xs[i] = x(sensor.lng);
            ys[i] = y(sensor.lat);
        }
        if (userLat != null && userLng != null) {
            userX = x(userLng);
            userY = y(userLat);
        }
        // Road widths follow the zoom in meters, but stay visible when zoomed out and thin when zoomed in.
        // The paths are drawn scaled by pixelsPerMeter, so the widths are given in meters.
        float ppm = (float) pixelsPerMeter;
        campusPaints[CampusMap.ROAD_MAIN].setStrokeWidth(clamp(10 * ppm, roadMinPx * 2, roadMaxPx) / ppm);
        campusPaints[CampusMap.ROAD_STREET].setStrokeWidth(clamp(6 * ppm, roadMinPx * 1.5f, roadMaxPx) / ppm);
        campusPaints[CampusMap.ROAD_SERVICE].setStrokeWidth(clamp(4 * ppm, roadMinPx, roadMaxPx) / ppm);
        buildingEdge.setStrokeWidth(buildingEdgePx / ppm);
    }

    private float x(double lng) {
        return (float) (getWidth() / 2.0 + (lng - centerLng) * xPerDegree);
    }

    private float y(double lat) {
        return (float) (getHeight() / 2.0 - (lat - centerLat) * yPerDegree);
    }

    /**
     * Builds the campus paths in meters east (x) and south (y) of the fitted center, with the same
     * longitude scale as the projection; drawCampus() then only translates and scales the canvas.
     */
    private void buildCampus() {
        for (Path path : campusPaths) {
            path.reset();
        }
        if (campus == null) {
            return;
        }
        double mx = METERS_PER_DEGREE_LNG * cos;
        for (CampusMap.Shape shape : campus.shapes) {
            Path path = campusPaths[shape.kind];
            double[] p = shape.points;
            path.moveTo((float) ((p[1] - fitLng) * mx), (float) ((fitLat - p[0]) * METERS_PER_DEGREE_LAT));
            for (int i = 2; i < p.length; i += 2) {
                path.lineTo((float) ((p[i + 1] - fitLng) * mx), (float) ((fitLat - p[i]) * METERS_PER_DEGREE_LAT));
            }
            if (!isRoad(shape.kind)) {
                path.close();
            }
        }
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }

    static int stateColor(String state) {
        if (SensorState.FRESH.equals(state)) return Palette.FRESH;
        if (SensorState.STALE.equals(state)) return Palette.STALE;
        return Palette.NO_DATA;
    }

    static String stateLabel(String state) {
        if (SensorState.FRESH.equals(state)) return "최신";
        if (SensorState.STALE.equals(state)) return "오래됨";
        return "값 없음";
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        canvas.save();
        canvas.clipPath(frame);
        canvas.drawPath(frame, background);
        boolean drawn = campus != null && !sensors.isEmpty() && xPerDegree != 0;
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
            canvas.drawCircle(userX, userY, dot + Ui.dp(getContext(), 8), user);
            user.setAlpha(255);
            canvas.drawCircle(userX, userY, dot, user);
            canvas.drawCircle(userX, userY, dot, outline);
        }

        int count = Math.min(sensors.size(), xs.length);
        int selectedIndex = -1;
        // Every sensor gets a colored dot, so dense areas stay readable.
        for (int i = 0; i < count; i++) {
            Sensor sensor = sensors.get(i);
            if (selected != null && selected.id.equals(sensor.id)) {
                selectedIndex = i;
            }
            marker.setColor(stateColor(sensor.state));
            canvas.drawCircle(xs[i], ys[i], dot, marker);
            canvas.drawCircle(xs[i], ys[i], dot, outline);
            if (isChosen(sensor)) {
                canvas.drawCircle(xs[i], ys[i], dot + Ui.dp(getContext(), 4), ring);
            }
        }
        // Temperature tags only where they do not cover another tag; the selected sensor goes first, then
        // the chosen ones (always shown, with a check), then the rest.
        boolean names = count <= 12;
        int placedCount = 0;
        for (int pass = 0; pass < 3; pass++) {
            for (int i = 0; i < count; i++) {
                boolean isSelected = i == selectedIndex;
                boolean isChosen = isChosen(sensors.get(i));
                int wanted = isSelected ? 0 : isChosen ? 1 : 2;
                if (wanted != pass) {
                    continue;
                }
                placedCount = drawTag(canvas, i, isSelected, isChosen, names, placedCount);
            }
        }
        if (selectedIndex >= 0) {
            drawName(canvas, selectedIndex); // last, so no tag covers it
        }
        drawButtons(canvas);
        canvas.restore();
        canvas.drawPath(frame, border);
    }

    /** One temperature tag (skipped when it would cover another, unless selected or chosen). */
    private int drawTag(Canvas canvas, int i, boolean isSelected, boolean isChosen, boolean names, int placedCount) {
        float top = ys[i] - tagHeight - dot;
        RectF tag = placed[placedCount];
        tag.set(xs[i] - tagWidths[i] / 2, top, xs[i] + tagWidths[i] / 2, top + tagHeight);
        if (!isSelected && !isChosen && overlaps(tag, placedCount)) {
            return placedCount;
        }
        placedCount++;
        marker.setColor(stateColor(sensors.get(i).state));
        canvas.drawRoundRect(tag, tagHeight / 2, tagHeight / 2, marker);
        outline.setColor(isChosen ? Palette.RED : isSelected ? Palette.INK : Palette.WHITE);
        canvas.drawRoundRect(tag, tagHeight / 2, tagHeight / 2, outline);
        outline.setColor(Palette.WHITE);
        canvas.drawText(tagLabels[i], tag.centerX(),
                tag.centerY() - (markerText.descent() + markerText.ascent()) / 2, markerText);
        if (isChosen) {
            float radius = Ui.dp(getContext(), 8);
            canvas.drawCircle(tag.right, tag.top, radius, badge);
            canvas.drawCircle(tag.right, tag.top, radius, outline);
            canvas.save();
            canvas.translate(tag.right - checkIcon.getIntrinsicWidth() / 2f,
                    tag.top - checkIcon.getIntrinsicHeight() / 2f);
            checkIcon.draw(canvas);
            canvas.restore();
        }
        if (isSelected) {
            // Keep the selected sensor's name clear of the tags placed after it.
            float half = label.measureText(sensors.get(i).name) / 2 + Ui.dp(getContext(), 4);
            float nameTop = ys[i] + dot + Ui.dp(getContext(), 2);
            placed[placedCount++].set(xs[i] - half, nameTop, xs[i] + half, nameTop + Ui.dp(getContext(), 16));
        } else if (names || isChosen) {
            drawName(canvas, i);
        }
        return placedCount;
    }

    private void drawButtons(Canvas canvas) {
        if (sensors.isEmpty()) {
            return;
        }
        drawButton(canvas, zoomInBox, plusIcon);
        drawButton(canvas, zoomOutBox, moved() ? minusIcon : minusIdleIcon);
        if (canLocate()) {
            drawButton(canvas, locateBox, locateIcon);
        }
    }

    private void drawButton(Canvas canvas, RectF box, Icons icon) {
        float radius = box.width() / 2;
        canvas.drawCircle(box.centerX(), box.centerY(), radius, button);
        canvas.drawCircle(box.centerX(), box.centerY(), radius, buttonEdge);
        canvas.save();
        canvas.translate(box.centerX() - icon.getIntrinsicWidth() / 2f, box.centerY() - icon.getIntrinsicHeight() / 2f);
        icon.draw(canvas);
        canvas.restore();
    }

    private void drawCampus(Canvas canvas) {
        canvas.save();
        canvas.translate(x(fitLng), y(fitLat));
        canvas.scale((float) pixelsPerMeter, (float) pixelsPerMeter);
        canvas.drawPath(campusPaths[CampusMap.GREEN], campusPaints[CampusMap.GREEN]);
        canvas.drawPath(campusPaths[CampusMap.WATER], campusPaints[CampusMap.WATER]);
        canvas.drawPath(campusPaths[CampusMap.ROAD_SERVICE], campusPaints[CampusMap.ROAD_SERVICE]);
        canvas.drawPath(campusPaths[CampusMap.ROAD_STREET], campusPaints[CampusMap.ROAD_STREET]);
        canvas.drawPath(campusPaths[CampusMap.ROAD_MAIN], campusPaints[CampusMap.ROAD_MAIN]);
        canvas.drawPath(campusPaths[CampusMap.BUILDING], campusPaints[CampusMap.BUILDING]);
        canvas.drawPath(campusPaths[CampusMap.BUILDING], buildingEdge);
        canvas.restore();
        // Main building names, skipping any that would be cut off at the edge or cover a sensor's tag and
        // name (drawn later, on top) or another building name.
        int boxes = 0;
        float half = Ui.dp(getContext(), 7);
        float gap = Ui.dp(getContext(), 4);
        labelBoxes[boxes++].set(zoomInBox.left, zoomInBox.top, zoomInBox.right, locateBox.bottom); // buttons
        float sensorHalf = Ui.dp(getContext(), 56);
        float nameBottom = dot + Ui.dp(getContext(), 18);
        for (int i = 0; i < Math.min(sensors.size(), xs.length); i++) {
            labelBoxes[boxes++].set(xs[i] - sensorHalf, ys[i] - tagHeight - dot, xs[i] + sensorHalf, ys[i] + nameBottom);
        }
        for (int n = 0; n < labelHalfWidths.length; n++) {
            CampusMap.Label item = campus.labels.get(n);
            float lx = x(item.lng);
            float ly = y(item.lat);
            float left = lx - labelHalfWidths[n] - gap;
            float right = lx + labelHalfWidths[n] + gap;
            float top = ly - half - gap;
            float bottom = ly + half + gap;
            if (left < 0 || right > getWidth() || top < 0 || bottom > getHeight()) {
                continue;
            }
            boolean clear = true;
            for (int k = 0; k < boxes; k++) {
                if (labelBoxes[k].intersects(left, top, right, bottom)) {
                    clear = false;
                    break;
                }
            }
            if (!clear) {
                continue;
            }
            labelBoxes[boxes++].set(left, top, right, bottom);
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

    private void drawName(Canvas canvas, int i) {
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

    private static final double[] SCALE_STEPS = {20, 50, 100, 200, 500, 1000, 2000};

    private void drawScale(Canvas canvas) {
        double target = Ui.dp(getContext(), 72) * metersPerPixel;
        double meters = SCALE_STEPS[0];
        for (double candidate : SCALE_STEPS) {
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
        scaler.onTouchEvent(event);
        float x = event.getX();
        float y = event.getY();
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = lastX = x;
                downY = lastY = y;
                dragging = false;
                pinched = false;
                resyncDrag = false;
                leftToPage = false;
                // Zoomed in, every drag moves the map; otherwise an up-down drag still scrolls the page.
                if (zoom > 1f) {
                    getParent().requestDisallowInterceptTouchEvent(true);
                }
                return true;
            case MotionEvent.ACTION_POINTER_DOWN:
                getParent().requestDisallowInterceptTouchEvent(true);
                return true;
            case MotionEvent.ACTION_POINTER_UP:
                resyncDrag = true; // the remaining finger continues the drag from where it is
                return true;
            case MotionEvent.ACTION_MOVE:
                if (scaler.isInProgress() || event.getPointerCount() > 1) {
                    return true;
                }
                if (resyncDrag) {
                    resyncDrag = false;
                    lastX = x;
                    lastY = y;
                    return true;
                }
                if (leftToPage) {
                    return true;
                }
                if (!dragging && Math.hypot(x - downX, y - downY) > touchSlop) {
                    // Not zoomed in (even after a sideways pan): a mostly vertical drag scrolls the page.
                    if (zoom <= 1f && Math.abs(y - downY) > Math.abs(x - downX)) {
                        leftToPage = true;
                        return true;
                    }
                    dragging = true;
                    getParent().requestDisallowInterceptTouchEvent(true);
                }
                if (dragging) {
                    panBy(x - lastX, y - lastY);
                }
                lastX = x;
                lastY = y;
                return true;
            case MotionEvent.ACTION_UP:
                if (!dragging && !pinched && !leftToPage) {
                    tap(x, y, event.getEventTime());
                } else if (dragging || pinched) {
                    announceChange();
                }
                performClick();
                return true;
            case MotionEvent.ACTION_CANCEL:
                return true;
            default:
                return super.onTouchEvent(event);
        }
    }

    private void tap(float x, float y, long time) {
        int button = buttonAt(x, y);
        if (button != NONE) {
            press(button);
            return;
        }
        Sensor hit = sensorAt(x, y);
        if (hit != null) {
            // A marker tap always selects, even right after another tap close by.
            lastTapAt = 0;
            pick(hit);
            return;
        }
        boolean doubleTap = time - lastTapAt < ViewConfiguration.getDoubleTapTimeout()
                && Math.hypot(x - lastTapX, y - lastTapY) < doubleTapRadius;
        lastTapAt = time;
        lastTapX = x;
        lastTapY = y;
        if (doubleTap && moved()) {
            lastTapAt = 0;
            resetView();
            announceChange();
        }
    }

    private static final int NONE = Integer.MIN_VALUE;
    private static final int ID_ZOOM_IN = 1;
    private static final int ID_ZOOM_OUT = 2;
    private static final int ID_LOCATE = 3;
    /** Virtual view id of sensor i is ID_SENSOR + i. */
    private static final int ID_SENSOR = 100;

    private int buttonAt(float x, float y) {
        if (sensors.isEmpty()) {
            return NONE;
        }
        if (contains(zoomInBox, buttonSlop, x, y)) return ID_ZOOM_IN;
        if (contains(zoomOutBox, buttonSlop, x, y)) return ID_ZOOM_OUT;
        if (canLocate() && contains(locateBox, buttonSlop, x, y)) return ID_LOCATE;
        return NONE;
    }

    private static boolean contains(RectF box, float slop, float x, float y) {
        return x >= box.left - slop && x < box.right + slop && y >= box.top - slop && y < box.bottom + slop;
    }

    private int sensorIndexAt(float x, float y) {
        float best = hitRadius;
        int hit = -1;
        for (int i = 0; i < sensors.size() && i < xs.length; i++) {
            float distance = (float) Math.hypot(x - xs[i], y - ys[i]);
            if (distance < best) {
                best = distance;
                hit = i;
            }
        }
        return hit;
    }

    private Sensor sensorAt(float x, float y) {
        int index = sensorIndexAt(x, y);
        return index < 0 ? null : sensors.get(index);
    }

    private void press(int button) {
        if (button == ID_ZOOM_IN) {
            zoomAround(getWidth() / 2f, getHeight() / 2f, zoom * ZOOM_STEP);
        } else if (button == ID_ZOOM_OUT) {
            zoomAround(getWidth() / 2f, getHeight() / 2f, zoom / ZOOM_STEP);
        } else if (button == ID_LOCATE) {
            locate();
        }
        announceChange();
    }

    private void pick(Sensor sensor) {
        if (multiSelect) {
            toggle(chosen, sensor.id);
            describe();
            changed();
            if (chosenListener != null) {
                chosenListener.onChosen(chosen());
            }
            return;
        }
        select(sensor);
        if (listener != null) {
            listener.onSelect(sensor);
        }
    }

    @Override public boolean performClick() {
        return super.performClick();
    }

    /** Redraws and tells accessibility services the markers may have moved. */
    private void changed() {
        invalidate();
        announceChange();
    }

    // ---- Accessibility: buttons and markers as virtual views ----

    private int focusedNode = NONE;
    private int hoveredNode = NONE;

    @Override public AccessibilityNodeProvider getAccessibilityNodeProvider() {
        if (nodes == null) {
            nodes = new MapNodes();
        }
        return nodes;
    }

    private boolean accessibilityOn() {
        return accessibility != null && accessibility.isEnabled();
    }

    private void announceChange() {
        ViewParent parent = getParent();
        if (!accessibilityOn() || parent == null) {
            return;
        }
        AccessibilityEvent event = newEvent(AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED);
        event.setContentChangeTypes(AccessibilityEvent.CONTENT_CHANGE_TYPE_SUBTREE);
        event.setSource(this);
        parent.requestSendAccessibilityEvent(this, event);
    }

    @SuppressWarnings("deprecation") // new AccessibilityEvent(int) needs API 30; minSdk is 26
    private static AccessibilityEvent newEvent(int type) {
        return AccessibilityEvent.obtain(type);
    }

    /** The virtual views shown now: the buttons, then each marker inside the map. */
    private List<Integer> nodeIds() {
        List<Integer> ids = new ArrayList<>();
        if (sensors.isEmpty() || xPerDegree == 0) {
            return ids;
        }
        ids.add(ID_ZOOM_IN);
        ids.add(ID_ZOOM_OUT);
        if (canLocate()) {
            ids.add(ID_LOCATE);
        }
        for (int i = 0; i < sensors.size() && i < xs.length; i++) {
            if (xs[i] >= 0 && xs[i] <= getWidth() && ys[i] >= 0 && ys[i] <= getHeight()) {
                ids.add(ID_SENSOR + i);
            }
        }
        return ids;
    }

    private Rect nodeBounds(int id) {
        RectF box;
        if (id == ID_ZOOM_IN) {
            box = zoomInBox;
        } else if (id == ID_ZOOM_OUT) {
            box = zoomOutBox;
        } else if (id == ID_LOCATE) {
            box = locateBox;
        } else {
            int i = id - ID_SENSOR;
            if (i < 0 || i >= sensors.size() || i >= xs.length) {
                return null;
            }
            box = new RectF(xs[i] - hitRadius * 0.7f, ys[i] - tagHeight - dot, xs[i] + hitRadius * 0.7f, ys[i] + dot * 2);
        }
        Rect bounds = new Rect((int) (box.left - buttonSlop), (int) (box.top - buttonSlop),
                (int) (box.right + buttonSlop), (int) (box.bottom + buttonSlop));
        return bounds.intersect(0, 0, getWidth(), getHeight()) ? bounds : null;
    }

    private CharSequence nodeLabel(int id) {
        if (id == ID_ZOOM_IN) return "지도 확대";
        if (id == ID_ZOOM_OUT) return moved() ? "지도 축소" : "지도 축소, 처음 화면";
        if (id == ID_LOCATE) return "내 위치로 이동";
        Sensor sensor = sensors.get(id - ID_SENSOR);
        return markerLabel(sensor, isChosen(sensor));
    }

    /** TalkBack text of a marker: "4번, 선택됨, 11.0℃, 최신" when chosen, else without "선택됨". */
    static String markerLabel(Sensor sensor, boolean isChosen) {
        return sensor.name + (isChosen ? ", 선택됨" : "") + ", "
                + (sensor.temperatureC == null ? "기온 값 없음" : Format.temp(sensor.temperatureC))
                + ", " + stateLabel(sensor.state);
    }

    private boolean isNode(int id) {
        return nodeIds().contains(id);
    }

    private void sendNodeEvent(int id, int type) {
        ViewParent parent = getParent();
        if (!accessibilityOn() || parent == null || !isNode(id)) {
            return;
        }
        AccessibilityEvent event = newEvent(type);
        event.setPackageName(getContext().getPackageName());
        event.setClassName(Button.class.getName());
        event.setSource(this, id);
        event.setEnabled(true);
        event.getText().add(nodeLabel(id));
        parent.requestSendAccessibilityEvent(this, event);
    }

    private boolean clickNode(int id) {
        if (!isNode(id)) {
            return false;
        }
        if (id >= ID_SENSOR) {
            pick(sensors.get(id - ID_SENSOR));
        } else {
            press(id);
        }
        sendNodeEvent(id, AccessibilityEvent.TYPE_VIEW_CLICKED);
        return true;
    }

    /** With touch exploration on, the node under the finger gets hover events, so TalkBack reads it. */
    @Override public boolean dispatchHoverEvent(MotionEvent event) {
        if (!accessibilityOn() || !accessibility.isTouchExplorationEnabled()) {
            return super.dispatchHoverEvent(event);
        }
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_HOVER_ENTER:
            case MotionEvent.ACTION_HOVER_MOVE: {
                int id = nodeAt(event.getX(), event.getY());
                setHovered(id);
                return id != NONE || super.dispatchHoverEvent(event);
            }
            case MotionEvent.ACTION_HOVER_EXIT:
                if (hoveredNode != NONE) {
                    setHovered(NONE);
                    return true;
                }
                return super.dispatchHoverEvent(event);
            default:
                return super.dispatchHoverEvent(event);
        }
    }

    private int nodeAt(float x, float y) {
        int button = buttonAt(x, y);
        if (button != NONE) {
            return button;
        }
        int index = sensorIndexAt(x, y);
        return index < 0 ? NONE : ID_SENSOR + index;
    }

    private void setHovered(int id) {
        if (hoveredNode == id) {
            return;
        }
        int previous = hoveredNode;
        hoveredNode = id;
        if (id != NONE) {
            sendNodeEvent(id, AccessibilityEvent.TYPE_VIEW_HOVER_ENTER);
        }
        if (previous != NONE) {
            sendNodeEvent(previous, AccessibilityEvent.TYPE_VIEW_HOVER_EXIT);
        }
    }

    private final class MapNodes extends AccessibilityNodeProvider {
        @Override public AccessibilityNodeInfo createAccessibilityNodeInfo(int id) {
            if (id == HOST_VIEW_ID) {
                AccessibilityNodeInfo info = newInfo(SensorMapView.this);
                onInitializeAccessibilityNodeInfo(info);
                for (int child : nodeIds()) {
                    info.addChild(SensorMapView.this, child);
                }
                return info;
            }
            Rect bounds = isNode(id) ? nodeBounds(id) : null;
            if (bounds == null) {
                return null;
            }
            AccessibilityNodeInfo info = newInfo(SensorMapView.this, id);
            info.setPackageName(getContext().getPackageName());
            info.setClassName(Button.class.getName());
            info.setParent(SensorMapView.this);
            info.setContentDescription(nodeLabel(id));
            setBoundsInParent(info, bounds);
            int[] origin = new int[2];
            getLocationOnScreen(origin);
            Rect screen = new Rect(bounds);
            screen.offset(origin[0], origin[1]);
            info.setBoundsInScreen(screen);
            info.setVisibleToUser(true);
            info.setEnabled(id != ID_ZOOM_OUT || moved());
            info.setClickable(true);
            info.setFocusable(true);
            info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_CLICK);
            if (id >= ID_SENSOR) {
                Sensor sensor = sensors.get(id - ID_SENSOR);
                info.setSelected(isChosen(sensor) || (selected != null && selected.id.equals(sensor.id)));
                if (multiSelect) {
                    info.setCheckable(true);
                    info.setChecked(isChosen(sensor));
                }
            }
            if (focusedNode == id) {
                info.setAccessibilityFocused(true);
                info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_CLEAR_ACCESSIBILITY_FOCUS);
            } else {
                info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_ACCESSIBILITY_FOCUS);
            }
            return info;
        }

        @Override public boolean performAction(int id, int action, Bundle arguments) {
            if (id == HOST_VIEW_ID) {
                return performAccessibilityAction(action, arguments);
            }
            switch (action) {
                case AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS:
                    if (focusedNode == id || !isNode(id)) {
                        return false;
                    }
                    if (focusedNode != NONE) {
                        sendNodeEvent(focusedNode, AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUS_CLEARED);
                    }
                    focusedNode = id;
                    invalidate();
                    sendNodeEvent(id, AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUSED);
                    return true;
                case AccessibilityNodeInfo.ACTION_CLEAR_ACCESSIBILITY_FOCUS:
                    if (focusedNode != id) {
                        return false;
                    }
                    focusedNode = NONE;
                    invalidate();
                    sendNodeEvent(id, AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUS_CLEARED);
                    return true;
                case AccessibilityNodeInfo.ACTION_CLICK:
                    return clickNode(id);
                default:
                    return false;
            }
        }
    }

    @SuppressWarnings("deprecation") // the View constructors of AccessibilityNodeInfo need API 30
    private static AccessibilityNodeInfo newInfo(View host) {
        return AccessibilityNodeInfo.obtain(host);
    }

    @SuppressWarnings("deprecation")
    private static AccessibilityNodeInfo newInfo(View host, int virtualId) {
        return AccessibilityNodeInfo.obtain(host, virtualId);
    }

    @SuppressWarnings("deprecation") // still read by older TalkBack versions
    private static void setBoundsInParent(AccessibilityNodeInfo info, Rect bounds) {
        info.setBoundsInParent(bounds);
    }
}
