package kr.ac.chungbuk.closet.home;

import android.Manifest;
import android.animation.LayoutTransition;
import android.app.Activity;
import android.content.Intent;
import android.graphics.Rect;
import android.location.Location;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import kr.ac.chungbuk.closet.MainActivity;
import kr.ac.chungbuk.closet.collect.CollectionUpload;

import kr.ac.chungbuk.closet.ui.Async;
import kr.ac.chungbuk.closet.ui.BottomTabs;
import kr.ac.chungbuk.closet.ui.ErrorText;
import kr.ac.chungbuk.closet.ui.Format;
import kr.ac.chungbuk.closet.ui.Icons;
import kr.ac.chungbuk.closet.ui.Json;
import kr.ac.chungbuk.closet.ui.KoreanTime;
import kr.ac.chungbuk.closet.ui.Palette;
import kr.ac.chungbuk.closet.ui.ScreenCache;
import kr.ac.chungbuk.closet.ui.ScreenFrame;
import kr.ac.chungbuk.closet.ui.Session;
import kr.ac.chungbuk.closet.ui.Ui;

import org.json.JSONArray;
import org.json.JSONObject;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * U3 센서 지도: 센서 위치·기온, 상태별 색, 동기화 지연 배너 (A5). 현재 위치에서
 * {@link NearbySensors#RADIUS_M} 안의 센서에는 "수집 가능한 센서" 표시를 붙이고, 그 센서를 누르면
 * 목록에서 바로 아래에 U4 수집 버튼을 끼워 넣는다 (홈에 있던 수집 진입점).
 */
public final class MapActivity extends Activity {
    private static final int LOCATION_REQUEST = 31;

    private TextView subtitle;
    private TextView banner;
    private TextView status;
    private SensorMapView mapView;
    private TextView detail;
    private TextView detailMeta;
    private TextView detailTemp;
    private LinearLayout list;
    private TextView collectHint;
    private TextView retry;
    private Button collect;
    private Location location;
    /** Follows the location while the tab is shown (onResume to onPause). */
    private DeviceLocation.Watch watch;
    private boolean locationFailed;
    /** No location this long after the watch started: offer "다시 찾기" (the watch keeps running). */
    private static final long LOCATION_TIMEOUT_MS = 15_000L;
    private final Runnable locationTimeout = () -> {
        if (location == null) {
            locationFailed = true;
            showList();
        }
    };
    private JSONObject lastMap;
    /** The sensors of lastMap as drawn, so a new location only redoes the list and the user's dot. */
    private final List<SensorMapView.Sensor> sensors = new ArrayList<>();
    private String selectedId;
    /** Set when U4 is being opened, so a quick second tap does not open it twice. Cleared in onResume. */
    private boolean openingCollect;
    private final List<String> collectable = new ArrayList<>();
    private final java.util.Map<String, View> rows = new java.util.HashMap<>();
    /** Refreshes the "n분 후 적립" wording while the button is shown. */
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            updateCollectLabel();
            collect.postDelayed(this, 30_000);
        }
    };

    private ScreenFrame frame;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        frame = ScreenFrame.install(this, BottomTabs.Tab.MAP, 150, false);
        LinearLayout hero = Ui.column(this);
        hero.addView(Ui.heroTitle(this, "센서 지도"));
        subtitle = Ui.heroSub(this, "센서 상태를 불러오는 중…");
        hero.addView(Ui.top(this, subtitle, 6));
        frame.heroContent.addView(hero);

        LinearLayout card = frame.card;
        banner = Ui.statusView(this);
        Ui.tone(banner, Ui.Tone.WARN);
        card.addView(banner);
        ((LinearLayout.LayoutParams) banner.getLayoutParams()).bottomMargin = Ui.dp(this, 12);
        status = Ui.statusView(this);
        card.addView(status);
        ((LinearLayout.LayoutParams) status.getLayoutParams()).bottomMargin = Ui.dp(this, 12);

        LinearLayout legend = Ui.row(this);
        legend.addView(legendItem("최신 (1시간 이내)", Palette.FRESH));
        legend.addView(legendItem("오래됨", Palette.STALE));
        legend.addView(legendItem("값 없음", Palette.NO_DATA));
        card.addView(legend);

        mapView = new SensorMapView(this);
        mapView.setOnSelect(this::select);
        card.addView(mapView, Ui.lp(Ui.MATCH, Ui.dp(this, 240)));
        Ui.top(this, mapView, 12);

        // Detail of the tapped sensor: name and state on the left, its reading on the right.
        LinearLayout detailBox = Ui.row(this);
        detailBox.setBackground(Ui.round(Palette.SURFACE, Ui.dp(this, Ui.R_BLOCK)));
        detailBox.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 14));
        detailBox.setMinimumHeight(Ui.dp(this, 64));
        detailBox.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        LinearLayout detailTexts = Ui.column(this);
        detail = Ui.text(this, "마커를 누르면 센서 정보를 볼 수 있어요.", 14, Palette.MUTED, false);
        detail.setCompoundDrawablesRelative(Icons.of(this, Icons.Type.PIN, Palette.MUTED, 16), null, null, null);
        detail.setCompoundDrawablePadding(Ui.dp(this, 8));
        detail.setGravity(Gravity.CENTER_VERTICAL);
        detailTexts.addView(detail);
        detailMeta = Ui.caption(this, "");
        detailMeta.setVisibility(View.GONE);
        detailTexts.addView(Ui.top(this, detailMeta, 2));
        detailBox.addView(detailTexts, Ui.weighted(1));
        detailTemp = Ui.reading(this, "", 28, Palette.INK);
        detailTemp.setVisibility(View.GONE);
        LinearLayout.LayoutParams tempParams = Ui.lp(Ui.WRAP, Ui.WRAP);
        tempParams.setMarginStart(Ui.dp(this, 12));
        detailBox.addView(detailTemp, tempParams);
        card.addView(Ui.top(this, detailBox, 12));

        card.addView(Ui.top(this, Ui.sectionTitle(this, "센서 목록"), 24));

        // An upload that failed earlier can be retried from here wherever the user is (U4 resends it).
        retry = Ui.text(this, "보내지 못한 수집이 있어요 · 다시 보내기 ›", 14, Palette.RED, true);
        retry.setGravity(Gravity.CENTER_VERTICAL);
        retry.setMinHeight(Ui.dp(this, 48));
        retry.setPadding(Ui.dp(this, 14), Ui.dp(this, 10), Ui.dp(this, 14), Ui.dp(this, 10));
        retry.setBackground(Ui.pressable(Ui.round(Palette.RED_TINT, Ui.dp(this, 12))));
        retry.setOnClickListener(view -> openCollect(MainActivity.retryCollectionIntent(this)));
        retry.setVisibility(View.GONE);
        card.addView(Ui.top(this, retry, 8));

        // Why a sensor is (not) marked collectable: permission, location service, distance.
        collectHint = Ui.text(this, "", 13, Palette.MUTED, false);
        collectHint.setGravity(Gravity.CENTER_VERTICAL);
        collectHint.setMinHeight(Ui.dp(this, 48));
        collectHint.setCompoundDrawablesRelative(Icons.of(this, Icons.Type.PIN, Palette.MUTED, 16), null, null, null);
        collectHint.setCompoundDrawablePadding(Ui.dp(this, 8));
        collectHint.setVisibility(View.GONE);
        card.addView(Ui.top(this, collectHint, 4));

        list = Ui.column(this);
        // Inserting the collect button under a row slides the rows below it down instead of jumping.
        LayoutTransition slide = new LayoutTransition();
        slide.setDuration(220);
        list.setLayoutTransition(slide);
        card.addView(Ui.top(this, list, 0));

        collect = Ui.primary(this, "근처 센서에서 수집하기 · +100P");
        collect.setOnClickListener(view -> {
            if (selectedId != null && collectable.contains(selectedId)) {
                openCollect(MainActivity.collectSensorIntent(this, selectedId));
            }
        });
    }

    @Override protected void onPause() {
        super.onPause();
        collect.removeCallbacks(tick);
        stopWatching();
    }

    @Override protected void onResume() {
        super.onResume();
        location = DeviceLocation.lastKnown(this);
        openingCollect = false;
        if (lastMap != null) {
            // Coming back from U4: redraw the last map so the retry row, hint and collect button follow
            // the pending upload at once, even if the refresh below fails.
            render(lastMap);
        } else {
            updatePendingRetry();
        }
        collect.removeCallbacks(tick);
        collect.post(tick);
        String token = Session.token(this);
        Async.run(this, () -> Session.api().getMap(token), this::render,
                error -> {
                    if (!Session.restartIfUnauthorized(this, error)) {
                        frame.hideLoading();
                        Ui.status(status, ErrorText.forError(error));
                    }
                });
        startWatching();
    }

    /**
     * Follows the location until onPause, so walking updates the dot, the distances and which sensors are
     * collectable. The location kept from before (lastKnown) shows until the first new fix.
     */
    private void startWatching() {
        stopWatching();
        locationFailed = false;
        watch = DeviceLocation.watch(this, this::moveTo);
        if (location == null) {
            mapView.postDelayed(locationTimeout, LOCATION_TIMEOUT_MS);
        }
    }

    private void stopWatching() {
        mapView.removeCallbacks(locationTimeout);
        if (watch != null) {
            watch.stop();
            watch = null;
        }
    }

    private void moveTo(Location found) {
        location = found;
        locationFailed = false;
        mapView.removeCallbacks(locationTimeout);
        mapView.setUser(found.getLatitude(), found.getLongitude());
        showList();
    }

    private void openCollect(Intent intent) {
        if (openingCollect) {
            return;
        }
        openingCollect = true;
        startActivity(intent);
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        if (requestCode == LOCATION_REQUEST) {
            onResume(); // also restarts the watch, now with the permission
        }
    }

    private View legendItem(String text, int color) {
        TextView item = Ui.text(this, text, 12, Palette.MUTED, false);
        android.graphics.drawable.GradientDrawable dot = Ui.round(color, Ui.dp(this, 999));
        dot.setBounds(0, 0, Ui.dp(this, 10), Ui.dp(this, 10));
        item.setCompoundDrawablesRelative(dot, null, null, null);
        item.setCompoundDrawablePadding(Ui.dp(this, 6));
        item.setGravity(Gravity.CENTER_VERTICAL);
        item.setPadding(0, 0, Ui.dp(this, 14), 0);
        return item;
    }

    /** Runs after onCreate built the views: back on this tab, show the last map at once (onResume refreshes). */
    @Override protected void onPostCreate(Bundle savedInstanceState) {
        super.onPostCreate(savedInstanceState);
        JSONObject last = ScreenCache.get(this, ScreenCache.MAP, JSONObject.class);
        if (last != null) {
            render(last);
        } else {
            frame.showLoading();
        }
    }

    /** A new A5 response, or the kept one when the tab opens. */
    private void render(JSONObject map) {
        lastMap = map;
        ScreenCache.put(this, ScreenCache.MAP, map);
        frame.hideLoading();
        Ui.status(status, null);
        Instant synced = KoreanTime.parse(Json.str(map, "synced_at"));
        boolean delayed = map.optBoolean("delayed");
        banner.setVisibility(delayed ? View.VISIBLE : View.GONE);
        banner.setText("갱신 지연 · 연구실 센서 값 동기화가 늦어지고 있어요."
                + (synced == null ? "" : " 마지막 동기화 " + KoreanTime.clock(synced)));

        sensors.clear();
        Instant now = Instant.now();
        JSONArray values = Json.array(map, "sensors");
        for (int i = 0; i < values.length(); i++) {
            JSONObject sensor = values.optJSONObject(i);
            Double lat = Json.num(sensor, "lat");
            Double lng = Json.num(sensor, "lng");
            if (sensor == null || lat == null || lng == null) {
                continue;
            }
            String name = Json.str(sensor, "name");
            String measuredAt = Json.str(sensor, "measured_at");
            // A kept or unrefreshed map may still say FRESH an hour later; judge it as of now.
            String state = SensorState.at(sensor.optString("state", SensorState.NO_DATA),
                    KoreanTime.parse(measuredAt), now);
            sensors.add(new SensorMapView.Sensor(sensor.optString("id"), name == null ? sensor.optString("id") : name,
                    lat, lng, Json.num(sensor, "temperature_c"), state, measuredAt));
        }
        subtitle.setText("센서 " + sensors.size() + "곳"
                + (synced == null ? "" : " · " + KoreanTime.clock(synced) + " 동기화"));
        mapView.setSensors(sensors, location == null ? null : location.getLatitude(),
                location == null ? null : location.getLongitude());
        showList();
    }

    /**
     * The list, the collect hint and button, and the open detail, for the sensors and the location now.
     * A new location redoes only this (and the user's dot), so it never clears an error in the status line.
     */
    private void showList() {
        if (lastMap == null) {
            return;
        }
        List<SensorMapView.Sensor> sorted = new ArrayList<>(sensors);
        if (location != null) {
            sorted.sort(Comparator.comparingDouble(s -> NearbySensors.distanceM(
                    location.getLatitude(), location.getLongitude(), s.lat, s.lng)));
        } else {
            sorted.sort(Comparator.comparing(s -> s.name));
        }
        markCollectable(sorted);
        LayoutTransition slide = list.getLayoutTransition();
        list.setLayoutTransition(null); // no animation when the whole list is rebuilt
        detachCollect();
        list.removeAllViews();
        rows.clear();
        if (sorted.isEmpty()) {
            list.addView(Ui.top(this, Ui.empty(this, Icons.Type.SIGNAL, "등록된 센서가 없어요."), 8));
        }
        for (int i = 0; i < sorted.size(); i++) {
            SensorMapView.Sensor sensor = sorted.get(i);
            LinearLayout row = Ui.row(this);
            row.setMinimumHeight(Ui.dp(this, 64));
            row.setPadding(Ui.dp(this, 4), Ui.dp(this, 10), Ui.dp(this, 4), Ui.dp(this, 10));
            row.setBackground(Ui.pressable(Ui.round(Palette.WHITE, Ui.dp(this, 12))));
            // State dot inside a soft ring of the same color, so the state reads at a glance.
            View dot = new View(this);
            int color = SensorMapView.stateColor(sensor.state);
            android.graphics.drawable.GradientDrawable ring = Ui.round(color, Ui.dp(this, 999));
            ring.setStroke(Ui.dp(this, 4), (color & 0x00FFFFFF) | 0x33000000);
            dot.setBackground(ring);
            row.addView(dot, Ui.lp(Ui.dp(this, 18), Ui.dp(this, 18)));
            LinearLayout texts = Ui.column(this);
            texts.setPadding(Ui.dp(this, 14), 0, Ui.dp(this, 8), 0);
            LinearLayout nameLine = Ui.row(this);
            TextView name = Ui.text(this, sensor.name, 15, Palette.INK, true);
            name.setMaxLines(1);
            name.setEllipsize(android.text.TextUtils.TruncateAt.END);
            nameLine.setGravity(Gravity.CENTER_VERTICAL);
            nameLine.addView(name, Ui.lp(Ui.WRAP, Ui.WRAP));
            if (collectable.contains(sensor.id)) {
                TextView badge = Ui.chip(this, "수집 가능한 센서", Palette.RED, Palette.RED_TINT);
                badge.setTextSize(11);
                badge.setPadding(Ui.dp(this, 8), Ui.dp(this, 3), Ui.dp(this, 8), Ui.dp(this, 3));
                LinearLayout.LayoutParams badgeParams = Ui.lp(Ui.WRAP, Ui.WRAP);
                badgeParams.setMarginStart(Ui.dp(this, 6));
                nameLine.addView(badge, badgeParams);
            }
            texts.addView(nameLine);
            texts.addView(Ui.caption(this, secondary(sensor)));
            row.addView(texts, Ui.weighted(1));
            row.addView(Ui.reading(this, sensor.temperatureC == null ? "—" : Format.temp(sensor.temperatureC),
                    19, sensor.temperatureC == null ? Palette.MUTED : Palette.INK));
            row.setOnClickListener(view -> {
                mapView.select(sensor);
                select(sensor);
            });
            rows.put(sensor.id, row);
            list.addView(row);
            if (i < sorted.size() - 1) {
                list.addView(Ui.insetDivider(this, 36));
            }
        }
        list.setLayoutTransition(slide);
        if (selectedId != null) {
            for (SensorMapView.Sensor sensor : sorted) {
                if (sensor.id.equals(selectedId)) {
                    showDetail(sensor); // the distance in it follows the location
                    placeCollect(sensor, false);
                }
            }
        }
    }

    /**
     * Sensors within {@link NearbySensors#RADIUS_M} of the current location, and the hint that says why
     * none are. On the Prism mock server the nearest sensor (or the first one without a location) counts
     * as collectable, as the home collect button did, so U4 can be tried away from campus.
     */
    private void markCollectable(List<SensorMapView.Sensor> sorted) {
        collectable.clear();
        boolean pending = updatePendingRetry();
        collectHint.setOnClickListener(null);
        collectHint.setClickable(false);
        String hint = null;
        if (location != null) {
            for (SensorMapView.Sensor sensor : sorted) {
                if (NearbySensors.isNearby(NearbySensors.distanceM(
                        location.getLatitude(), location.getLongitude(), sensor.lat, sensor.lng))) {
                    collectable.add(sensor.id);
                }
            }
        }
        if (collectable.isEmpty() && Session.isMockServer() && !sorted.isEmpty()) {
            collectable.add(sorted.get(0).id);
        }
        if (pending) {
            hint = "새로 수집하려면 보류 중인 업로드를 먼저 다시 시도해 주세요";
        } else if (sorted.isEmpty()) {
            hint = null;
        } else if (!collectable.isEmpty()) {
            hint = "수집 가능한 센서를 누르면 수집 버튼이 나와요";
        } else if (!DeviceLocation.hasPrecisePermission(this)) {
            hint = "정확한 위치를 허용하면 수집 가능한 센서를 표시해 드려요 ›";
            collectHint.setOnClickListener(view -> requestPermissions(new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION},
                    LOCATION_REQUEST));
        } else if (!DeviceLocation.servicesOn(this)) {
            hint = "위치 서비스를 켜면 수집 가능한 센서를 찾을 수 있어요";
        } else if (location == null) {
            if (locationFailed) {
                hint = "현재 위치를 확인하지 못했어요 · 다시 찾기 ›";
                collectHint.setOnClickListener(view -> {
                    startWatching();
                    showList(); // shows "확인하는 중" while the new watch waits for a fix
                });
            } else {
                hint = "현재 위치를 확인하는 중이에요";
            }
        } else {
            hint = Math.round(NearbySensors.RADIUS_M) + "m 안에 수집 가능한 센서가 없어요";
        }
        collectHint.setText(hint == null ? "" : hint);
        collectHint.setTextColor(collectHint.hasOnClickListeners() ? Palette.RED : Palette.MUTED);
        collectHint.setVisibility(hint == null ? View.GONE : View.VISIBLE);
    }

    private boolean updatePendingRetry() {
        boolean pending = new CollectionUpload(Session.storage(this), Session.api()).hasPending();
        retry.setVisibility(pending ? View.VISIBLE : View.GONE);
        if (pending) {
            detachCollect();
        }
        return pending;
    }

    /** Marker or row tapped: show its detail and, for a collectable sensor, the collect button under its row. */
    private void select(SensorMapView.Sensor sensor) {
        showDetail(sensor);
        selectedId = sensor.id;
        placeCollect(sensor, true);
    }

    private void placeCollect(SensorMapView.Sensor sensor, boolean reveal) {
        View row = rows.get(sensor.id);
        if (row == null || !collectable.contains(sensor.id) || retry.getVisibility() == View.VISIBLE) {
            detachCollect();
            return;
        }
        int at = list.indexOfChild(row) + 1;
        if (collect.getParent() == list && list.indexOfChild(collect) == at) {
            return;
        }
        detachCollect();
        at = list.indexOfChild(row) + 1;
        LinearLayout.LayoutParams params = Ui.lp(Ui.MATCH, Ui.dp(this, 52));
        params.topMargin = Ui.dp(this, 4);
        params.bottomMargin = Ui.dp(this, 12);
        list.addView(collect, at, params);
        updateCollectLabel();
        if (reveal) {
            // A marker tap may select a row below the fold; bring the button into view.
            collect.postDelayed(() -> collect.requestRectangleOnScreen(
                    new Rect(0, 0, collect.getWidth(), collect.getHeight() + Ui.dp(this, 16)), false), 240);
        }
    }

    /** +100P, or how long until the selected sensor pays again after this phone's last paid collection. */
    private void updateCollectLabel() {
        long wait = PointCooldown.remainingMs(this, selectedId, System.currentTimeMillis());
        collect.setText("근처 센서에서 수집하기 · " + (wait > 0 ? PointCooldown.waitLabel(wait) : "+100P"));
    }

    private void detachCollect() {
        if (collect.getParent() == list) {
            list.removeView(collect);
        }
    }

    private String secondary(SensorMapView.Sensor sensor) {
        StringBuilder line = new StringBuilder(SensorMapView.stateLabel(sensor.state));
        Instant measured = KoreanTime.parse(sensor.measuredAt);
        if (measured != null) {
            line.append(" · ").append(KoreanTime.clock(measured)).append(" 측정");
        }
        if (location != null) {
            long meters = Math.round(NearbySensors.distanceM(
                    location.getLatitude(), location.getLongitude(), sensor.lat, sensor.lng));
            line.append(" · ").append(meters >= 1000 ? String.format(java.util.Locale.US, "%.1fkm", meters / 1000.0)
                    : meters + "m");
        }
        return line.toString();
    }

    private void showDetail(SensorMapView.Sensor sensor) {
        detail.setTextColor(Palette.INK);
        detail.setTextSize(16);
        detail.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        detail.setCompoundDrawablesRelative(Icons.of(this, Icons.Type.PIN,
                SensorMapView.stateColor(sensor.state), 16), null, null, null);
        // Redrawn on every location fix; only a real change reaches the live region and TalkBack.
        setIfChanged(detail, sensor.name + " (" + sensor.id + ")");
        setIfChanged(detailMeta, (sensor.temperatureC == null ? "기온 값 없음" : "기온 " + Format.temp(sensor.temperatureC))
                + " · " + secondary(sensor));
        detailMeta.setVisibility(View.VISIBLE);
        setIfChanged(detailTemp, sensor.temperatureC == null ? "—" : Format.temp(sensor.temperatureC));
        detailTemp.setTextColor(sensor.temperatureC == null ? Palette.MUTED : Palette.INK);
        detailTemp.setVisibility(View.VISIBLE);
    }

    private static void setIfChanged(TextView view, CharSequence text) {
        if (!android.text.TextUtils.equals(view.getText(), text)) {
            view.setText(text);
        }
    }
}
