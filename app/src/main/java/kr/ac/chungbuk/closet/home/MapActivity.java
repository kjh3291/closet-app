package kr.ac.chungbuk.closet.home;

import android.app.Activity;
import android.location.Location;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import kr.ac.chungbuk.closet.ui.Async;
import kr.ac.chungbuk.closet.ui.BottomTabs;
import kr.ac.chungbuk.closet.ui.ErrorText;
import kr.ac.chungbuk.closet.ui.Format;
import kr.ac.chungbuk.closet.ui.Icons;
import kr.ac.chungbuk.closet.ui.Json;
import kr.ac.chungbuk.closet.ui.KoreanTime;
import kr.ac.chungbuk.closet.ui.Palette;
import kr.ac.chungbuk.closet.ui.ScreenFrame;
import kr.ac.chungbuk.closet.ui.Session;
import kr.ac.chungbuk.closet.ui.Ui;

import org.json.JSONArray;
import org.json.JSONObject;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** U3 센서 지도: 센서 위치·기온, 상태별 색, 동기화 지연 배너 (A5). */
public final class MapActivity extends Activity {
    private TextView subtitle;
    private TextView banner;
    private TextView status;
    private SensorMapView mapView;
    private TextView detail;
    private LinearLayout list;
    private Location location;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ScreenFrame frame = ScreenFrame.install(this, BottomTabs.Tab.MAP, 150, false);
        LinearLayout hero = Ui.column(this);
        hero.addView(Ui.heroText(this, "센서 지도", 22, true));
        subtitle = Ui.heroText(this, "센서 상태를 불러오는 중…", 13, false);
        hero.addView(Ui.top(this, subtitle, 6));
        frame.heroContent.addView(hero);

        LinearLayout card = frame.card;
        banner = Ui.text(this, "", 13, Palette.WARN_TEXT, false);
        banner.setBackground(Ui.round(Palette.WARN_BG, Ui.dp(this, 10)));
        banner.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10));
        banner.setCompoundDrawablesRelative(Icons.of(this, Icons.Type.ALERT, Palette.WARN_TEXT, 16), null, null, null);
        banner.setCompoundDrawablePadding(Ui.dp(this, 8));
        banner.setVisibility(View.GONE);
        card.addView(banner);
        status = Ui.text(this, "", 13, Palette.DARK_RED, false);
        Ui.status(status, null);
        card.addView(Ui.top(this, status, 4));

        LinearLayout legend = Ui.row(this);
        legend.addView(legendItem("최신 (1시간 이내)", Palette.FRESH));
        legend.addView(legendItem("오래됨", Palette.STALE));
        legend.addView(legendItem("값 없음", Palette.NO_DATA));
        card.addView(Ui.top(this, legend, 8));

        mapView = new SensorMapView(this);
        mapView.setOnSelect(this::showDetail);
        card.addView(mapView, Ui.lp(Ui.MATCH, Ui.dp(this, 340)));
        Ui.top(this, mapView, 10);

        detail = Ui.text(this, "마커를 누르면 센서 정보를 볼 수 있어요.", 13, Palette.MUTED, false);
        detail.setBackground(Ui.round(Palette.SURFACE, Ui.dp(this, 12)));
        detail.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
        card.addView(Ui.top(this, detail, 10));

        card.addView(Ui.top(this, Ui.sectionTitle(this, "센서 목록"), 18));
        list = Ui.column(this);
        card.addView(Ui.top(this, list, 6));
    }

    @Override protected void onResume() {
        super.onResume();
        location = DeviceLocation.lastKnown(this);
        String token = Session.token(this);
        Async.run(this, () -> Session.api().getMap(token), this::render,
                error -> {
                    if (!Session.restartIfUnauthorized(this, error)) {
                        Ui.status(status, ErrorText.forError(error));
                    }
                });
    }

    private View legendItem(String text, int color) {
        TextView item = Ui.text(this, text, 11, Palette.MUTED, false);
        android.graphics.drawable.GradientDrawable dot = Ui.round(color, Ui.dp(this, 999));
        dot.setBounds(0, 0, Ui.dp(this, 10), Ui.dp(this, 10));
        item.setCompoundDrawablesRelative(dot, null, null, null);
        item.setCompoundDrawablePadding(Ui.dp(this, 4));
        item.setGravity(Gravity.CENTER_VERTICAL);
        item.setPadding(0, 0, Ui.dp(this, 12), 0);
        return item;
    }

    private void render(JSONObject map) {
        Ui.status(status, null);
        Instant synced = KoreanTime.parse(Json.str(map, "synced_at"));
        boolean delayed = map.optBoolean("delayed");
        banner.setVisibility(delayed ? View.VISIBLE : View.GONE);
        banner.setText("갱신 지연 · 연구실 센서 값 동기화가 늦어지고 있어요."
                + (synced == null ? "" : " 마지막 동기화 " + KoreanTime.clock(synced)));

        List<SensorMapView.Sensor> sensors = new ArrayList<>();
        JSONArray values = Json.array(map, "sensors");
        for (int i = 0; i < values.length(); i++) {
            JSONObject sensor = values.optJSONObject(i);
            Double lat = Json.num(sensor, "lat");
            Double lng = Json.num(sensor, "lng");
            if (sensor == null || lat == null || lng == null) {
                continue;
            }
            String name = Json.str(sensor, "name");
            sensors.add(new SensorMapView.Sensor(sensor.optString("id"), name == null ? sensor.optString("id") : name,
                    lat, lng, Json.num(sensor, "temperature_c"), sensor.optString("state", "NO_DATA"),
                    Json.str(sensor, "measured_at")));
        }
        subtitle.setText("센서 " + sensors.size() + "곳"
                + (synced == null ? "" : " · " + KoreanTime.clock(synced) + " 동기화"));
        mapView.setSensors(sensors, location == null ? null : location.getLatitude(),
                location == null ? null : location.getLongitude());

        List<SensorMapView.Sensor> sorted = new ArrayList<>(sensors);
        if (location != null) {
            sorted.sort(Comparator.comparingDouble(s -> NearbySensors.distanceM(
                    location.getLatitude(), location.getLongitude(), s.lat, s.lng)));
        } else {
            sorted.sort(Comparator.comparing(s -> s.name));
        }
        list.removeAllViews();
        if (sorted.isEmpty()) {
            list.addView(Ui.text(this, "등록된 센서가 없어요.", 13, Palette.MUTED, false));
        }
        for (SensorMapView.Sensor sensor : sorted) {
            LinearLayout row = Ui.row(this);
            row.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 10));
            row.setBackground(Ui.pressable(Ui.round(Palette.WHITE, 0)));
            View dot = new View(this);
            dot.setBackground(Ui.round(SensorMapView.stateColor(sensor.state), Ui.dp(this, 999)));
            row.addView(dot, Ui.lp(Ui.dp(this, 10), Ui.dp(this, 10)));
            LinearLayout texts = Ui.column(this);
            texts.setPadding(Ui.dp(this, 10), 0, 0, 0);
            texts.addView(Ui.text(this, sensor.name, 14, Palette.INK, true));
            texts.addView(Ui.text(this, secondary(sensor), 12, Palette.MUTED, false));
            row.addView(texts, Ui.weighted(1));
            row.addView(Ui.text(this, sensor.temperatureC == null ? "—" : Format.temp(sensor.temperatureC),
                    16, Palette.INK, true));
            row.setOnClickListener(view -> {
                mapView.select(sensor);
                showDetail(sensor);
            });
            list.addView(row);
            list.addView(Ui.divider(this));
        }
    }

    private String stateLabel(String state) {
        if ("FRESH".equals(state)) return "최신";
        if ("STALE".equals(state)) return "오래됨";
        return "값 없음";
    }

    private String secondary(SensorMapView.Sensor sensor) {
        StringBuilder line = new StringBuilder(stateLabel(sensor.state));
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
        detail.setText(sensor.name + " (" + sensor.id + ")\n"
                + (sensor.temperatureC == null ? "기온 값 없음" : "기온 " + Format.temp(sensor.temperatureC))
                + " · " + secondary(sensor));
    }
}
