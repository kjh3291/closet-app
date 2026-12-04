package kr.ac.chungbuk.closet.home;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.location.Location;
import android.os.Bundle;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import kr.ac.chungbuk.closet.MainActivity;
import kr.ac.chungbuk.closet.api.ClosetApi;
import kr.ac.chungbuk.closet.closet.Clothes;
import kr.ac.chungbuk.closet.collect.CollectionUpload;
import kr.ac.chungbuk.closet.ui.Async;
import kr.ac.chungbuk.closet.ui.AvatarView;
import kr.ac.chungbuk.closet.ui.Bands;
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
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/** U2 홈: 체감 기온 히어로, 오늘의 추천, 피드백(A7), 맞춤 요청·수집 진입 (A3, A4, A5, A7). */
public final class HomeActivity extends Activity {
    private static final int LOCATION_REQUEST = 21;
    private static final String FEEDBACK_DAY = "home_feedback_day";
    private static final String FEEDBACK_FEEL = "home_feedback_feel";
    private static final String[] FEELS = {"COLD", "OK", "HOT"};
    private static final String[] FEEL_LABELS = {"추웠어요", "적당했어요", "더웠어요"};

    private SharedPreferences storage;
    private ClosetApi api;
    private ScreenFrame frame;
    private TextView date;
    private TextView points;
    private TextView source;
    private TextView feel;
    private TextView breakdown;
    private TextView band;
    private AvatarView avatar;
    private TextView status;
    private LinearLayout outfitGrid;
    private TextView emptyOutfit;
    private final TextView[] outfitNames = new TextView[4];
    private final TextView[] outfitTags = new TextView[4];
    private TextView message;
    private TextView feedbackReward;
    private TextView feedbackNote;
    private final Button[] feedbackButtons = new Button[3];
    private Button collect;
    private TextView collectHint;

    private JSONObject me;
    private JSONObject recommendation;
    private JSONObject map;
    private Location location;
    private final LocationLookupGate locationLookup = new LocationLookupGate();
    private boolean sending;
    private int generation;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        storage = Session.storage(this);
        api = Session.api();
        build();
    }

    @Override protected void onResume() {
        super.onResume();
        frame.refreshBackground();
        refresh();
    }

    private void build() {
        frame = ScreenFrame.install(this, BottomTabs.Tab.HOME, 330, true);
        buildHero(frame.heroContent);
        buildCard(frame.card);
    }

    private void buildHero(FrameLayout hero) {
        LinearLayout column = Ui.column(this);
        hero.addView(column, new FrameLayout.LayoutParams(Ui.MATCH, Ui.MATCH));

        LinearLayout top = Ui.row(this);
        date = Ui.heroText(this, KoreanTime.date(Instant.now()), 13, false);
        top.addView(date, Ui.weighted(1));
        points = Ui.heroText(this, "", 13, true);
        points.setShadowLayer(0, 0, 0, 0);
        points.setBackground(Ui.pressable(Ui.round(0x33FFFFFF, Ui.dp(this, 999))));
        points.setPadding(Ui.dp(this, 10), Ui.dp(this, 6), Ui.dp(this, 10), Ui.dp(this, 6));
        points.setCompoundDrawablePadding(Ui.dp(this, 4));
        points.setCompoundDrawablesRelative(Icons.of(this, Icons.Type.COINS, Palette.WHITE, 16), null, null, null);
        points.setGravity(Gravity.CENTER_VERTICAL);
        points.setOnClickListener(view -> BottomTabs.open(this, BottomTabs.Tab.POINTS));
        top.addView(points);
        ImageButton gear = new ImageButton(this);
        gear.setImageDrawable(Icons.of(this, Icons.Type.GEAR, Palette.WHITE, 20));
        gear.setBackground(Ui.pressable(Ui.round(0x33FFFFFF, Ui.dp(this, 999))));
        gear.setContentDescription("설정");
        gear.setOnClickListener(view -> startActivity(MainActivity.intent(this, MainActivity.SCREEN_SETTINGS)));
        LinearLayout.LayoutParams gearParams = Ui.lp(Ui.dp(this, 40), Ui.dp(this, 40));
        gearParams.setMarginStart(Ui.dp(this, 8));
        top.addView(gear, gearParams);
        column.addView(top);

        source = Ui.heroText(this, "", 12, false);
        source.setCompoundDrawablePadding(Ui.dp(this, 4));
        source.setCompoundDrawablesRelative(Icons.of(this, Icons.Type.PIN, Palette.WHITE, 14), null, null, null);
        source.setGravity(Gravity.CENTER_VERTICAL);
        column.addView(Ui.top(this, source, 14));

        LinearLayout feelLabel = Ui.row(this);
        feelLabel.addView(Ui.heroText(this, "내 체감 기온", 13, true));
        band = Ui.chip(this, "", Palette.DARK_GRAY, Palette.WHITE);
        LinearLayout.LayoutParams bandParams = Ui.lp(Ui.WRAP, Ui.WRAP);
        bandParams.setMarginStart(Ui.dp(this, 8));
        feelLabel.addView(band, bandParams);
        column.addView(Ui.top(this, feelLabel, 12));
        feel = Ui.heroText(this, "--℃", 76, false);
        feel.setTypeface(Ui.black());
        feel.setIncludeFontPadding(false);
        feel.setLetterSpacing(-0.03f);
        column.addView(feel);
        breakdown = Ui.heroText(this, "", 13, false);
        breakdown.setLineSpacing(0, 1.25f);
        breakdown.setMaxWidth(Ui.dp(this, 200));
        column.addView(Ui.top(this, breakdown, 8));

        avatar = new AvatarView(this);
        FrameLayout.LayoutParams avatarParams = new FrameLayout.LayoutParams(
                Ui.dp(this, 128), Ui.dp(this, 154), Gravity.BOTTOM | Gravity.END);
        avatarParams.bottomMargin = -Ui.dp(this, 16);
        hero.addView(avatar, avatarParams);
    }

    private void buildCard(LinearLayout card) {
        status = Ui.text(this, "", 13, Palette.DARK_RED, false);
        Ui.status(status, null);
        card.addView(status);

        card.addView(Ui.top(this, Ui.sectionTitle(this, "오늘의 추천"), 4));
        outfitGrid = Ui.column(this);
        for (int row = 0; row < 2; row++) {
            LinearLayout line = Ui.row(this);
            for (int col = 0; col < 2; col++) {
                int index = row * 2 + col;
                LinearLayout cell = Ui.column(this);
                cell.setBackground(Ui.round(Palette.SURFACE, Ui.dp(this, 12)));
                cell.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10));
                cell.addView(Ui.text(this, Clothes.slotLabel(Clothes.SLOTS[index]), 11, Palette.MUTED, false));
                outfitNames[index] = Ui.text(this, "—", 16, Palette.INK, true);
                cell.addView(outfitNames[index]);
                outfitTags[index] = Ui.text(this, "", 11, Palette.MUTED, false);
                cell.addView(outfitTags[index]);
                LinearLayout.LayoutParams params = Ui.weighted(1);
                if (col == 1) {
                    params.setMarginStart(Ui.dp(this, 8));
                }
                line.addView(cell, params);
            }
            outfitGrid.addView(Ui.top(this, line, row == 0 ? 0 : 8));
        }
        card.addView(Ui.top(this, outfitGrid, 12));
        emptyOutfit = Ui.text(this, "지금은 계산할 수 있는 센서 값이 없어 추천이 없어요. 근처 센서에서 수집하면 바로 계산해요.",
                14, Palette.MUTED, false);
        emptyOutfit.setBackground(Ui.round(Palette.SURFACE, Ui.dp(this, 12)));
        emptyOutfit.setPadding(Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14));
        emptyOutfit.setVisibility(View.GONE);
        card.addView(Ui.top(this, emptyOutfit, 12));

        message = Ui.text(this, "", 13, Palette.DARK_RED, false);
        card.addView(Ui.top(this, message, 12));

        LinearLayout feedbackHeader = Ui.row(this);
        feedbackHeader.addView(Ui.text(this, "오늘 옷차림 어땠어요?", 14, Palette.INK, true), Ui.weighted(1));
        feedbackReward = Ui.text(this, "+20P", 12, Palette.RED, true);
        feedbackReward.setCompoundDrawablePadding(Ui.dp(this, 4));
        feedbackHeader.addView(feedbackReward);
        card.addView(Ui.top(this, feedbackHeader, 16));
        LinearLayout feedbackRow = Ui.row(this);
        for (int i = 0; i < FEELS.length; i++) {
            String feelCode = FEELS[i];
            Button button = Ui.button(this, FEEL_LABELS[i], Palette.WHITE, Palette.INK, 40);
            button.setTextSize(13);
            button.setTypeface(Typeface.DEFAULT);
            button.setOnClickListener(view -> sendFeedback(feelCode));
            feedbackButtons[i] = button;
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, Ui.dp(this, 40), 1f);
            if (i > 0) {
                params.setMarginStart(Ui.dp(this, 6));
            }
            feedbackRow.addView(button, params);
        }
        card.addView(Ui.top(this, feedbackRow, 8));
        feedbackNote = Ui.text(this, "", 12, Palette.MUTED, false);
        feedbackNote.setVisibility(View.GONE);
        card.addView(Ui.top(this, feedbackNote, 6));

        SpannableStringBuilder link = new SpannableStringBuilder("추위·더위를 많이 탄다면 ");
        int start = link.length();
        link.append("맞춤 요청 보내기 ›");
        link.setSpan(new ForegroundColorSpan(Palette.RED), start, link.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        link.setSpan(new StyleSpan(Typeface.BOLD), start, link.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        TextView request = Ui.text(this, link, 12, Palette.MUTED, false);
        request.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 10));
        request.setOnClickListener(view -> startActivity(new Intent(this, RequestActivity.class)));
        card.addView(Ui.top(this, request, 4));

        card.addView(Ui.filler(this));
        collect = Ui.primary(this, "근처 센서에서 수집하기 · +100P");
        collect.setCompoundDrawablesRelative(Icons.of(this, Icons.Type.SIGNAL, Palette.WHITE, 18), null, null, null);
        collect.setCompoundDrawablePadding(Ui.dp(this, 6));
        collect.setOnClickListener(view -> startActivity(MainActivity.intent(this, MainActivity.SCREEN_COLLECT)));
        collect.setVisibility(View.GONE);
        card.addView(Ui.top(this, collect, 12));
        collectHint = Ui.text(this, "", 12, Palette.MUTED, false);
        collectHint.setGravity(Gravity.CENTER);
        collectHint.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
        card.addView(Ui.top(this, collectHint, 4));
    }

    private void refresh() {
        String token = Session.token(this);
        if (token.isEmpty()) {
            openSetup();
            return;
        }
        date.setText(KoreanTime.date(Instant.now()));
        location = DeviceLocation.lastKnown(this);
        load(token);
        if (location == null && DeviceLocation.hasPrecisePermission(this) && locationLookup.tryStart()) {
            DeviceLocation.requestCurrent(this, found -> {
                // Allow the next onResume to ask again when this lookup failed.
                locationLookup.finish();
                if (found != null) {
                    location = found;
                    load(Session.token(this));
                } else {
                    renderCollect();
                }
            });
        }
    }

    private void load(String token) {
        int current = ++generation;
        Double lat = location == null ? null : location.getLatitude();
        Double lng = location == null ? null : location.getLongitude();
        Async.run(this, () -> {
            JSONObject profile = api.getProfile(token);
            JSONObject recommended = api.getRecommendation(token, lat, lng);
            JSONObject sensors;
            try {
                sensors = api.getMap(token);
            } catch (IOException | JSONException e) {
                sensors = null; // The home still works without the map; the collect button stays hidden.
            }
            return new JSONObject[]{profile, recommended, sensors};
        }, result -> {
            if (current != generation) {
                return;
            }
            me = result[0];
            recommendation = result[1];
            map = result[2];
            if (Json.array(me, "styles").length() == 0) {
                openSetup();
                return;
            }
            Ui.status(status, null);
            render();
        }, error -> {
            if (Session.restartIfUnauthorized(this, error)) {
                return;
            }
            if (current != generation) {
                return;
            }
            Ui.status(status, ErrorText.forError(error));
            renderCollect();
        });
    }

    private void openSetup() {
        startActivity(MainActivity.intent(this, MainActivity.SCREEN_SETUP));
        finish();
    }

    private boolean noRecommendation() {
        JSONObject src = recommendation == null ? null : recommendation.optJSONObject("source");
        String type = src == null ? "NONE" : src.optString("type", "NONE");
        return "NONE".equals(type) || Json.num(recommendation, "feel_temp_c") == null
                || Json.str(recommendation, "band") == null;
    }

    private void render() {
        points.setText(Format.points(me.optInt("balance")));
        points.setContentDescription("포인트 " + Format.points(me.optInt("balance")) + ", 포인트 화면 열기");
        JSONObject src = recommendation.optJSONObject("source");
        boolean none = noRecommendation();
        source.setText(sourceLine(src, none));

        Double feelTemp = Json.num(recommendation, "feel_temp_c");
        feel.setText(none || feelTemp == null ? "--℃" : Format.temp(feelTemp));
        JSONObject adjustments = recommendation.optJSONObject("adjustments");
        Double sensorTemp = Json.num(src, "temperature_c");
        breakdown.setText("센서 " + (sensorTemp == null ? "--℃" : Format.temp(sensorTemp)) + "\n"
                + "체형 " + Format.offset(adjustments == null ? 0 : adjustments.optDouble("bmi_c", 0))
                + " · 피드백 " + Format.offset(adjustments == null ? 0 : adjustments.optDouble("feedback_c", 0))
                + " · 맞춤 " + Format.offset(adjustments == null ? 0 : adjustments.optDouble("request_c", 0)));
        String bandCode = Json.str(recommendation, "band");
        if (none || bandCode == null) {
            band.setVisibility(View.GONE);
        } else {
            band.setVisibility(View.VISIBLE);
            band.setText(Bands.label(bandCode));
            band.setTextColor(Bands.color(bandCode));
        }

        Map<String, String> wearing = new LinkedHashMap<>();
        JSONArray outfit = Json.array(recommendation, "outfit");
        for (int i = 0; i < Clothes.SLOTS.length; i++) {
            outfitNames[i].setText("없음");
            outfitTags[i].setText("");
        }
        for (int i = 0; i < outfit.length(); i++) {
            JSONObject item = outfit.optJSONObject(i);
            if (item == null) {
                continue;
            }
            String slot = item.optString("slot");
            String itemId = Json.str(item, "item_id");
            for (int s = 0; s < Clothes.SLOTS.length; s++) {
                if (Clothes.SLOTS[s].equals(slot) && itemId != null) {
                    String name = Json.str(item, "name");
                    Clothes.Item known = Clothes.find(itemId);
                    outfitNames[s].setText(name != null ? name : known != null ? known.name : itemId);
                    outfitTags[s].setText(item.optBoolean("owned") ? "옷장에 있음" : "옷장에 없음");
                    wearing.put(slot, itemId);
                }
            }
        }
        avatar.setOutfit(wearing);
        outfitGrid.setVisibility(none ? View.GONE : View.VISIBLE);
        emptyOutfit.setVisibility(none ? View.VISIBLE : View.GONE);
        String advice = Json.str(recommendation, "message");
        message.setText(advice == null ? "" : advice);
        message.setVisibility(none || advice == null || advice.isEmpty() ? View.GONE : View.VISIBLE);

        renderFeedback();
        renderCollect();
    }

    private String sourceLine(JSONObject src, boolean none) {
        if (none || src == null) {
            return "근처에서 쓸 수 있는 센서 값이 없어요";
        }
        StringBuilder line = new StringBuilder();
        if ("NEAREST".equals(src.optString("type"))) {
            String name = Json.str(src, "name");
            line.append(name == null ? "가까운 센서" : name);
            Double distance = Json.num(src, "distance_m");
            if (distance != null) {
                line.append(" · ").append(Math.round(distance)).append("m");
            }
        } else {
            line.append("캠퍼스 센서 중앙값");
        }
        Instant measured = KoreanTime.parse(Json.str(src, "measured_at"));
        if (measured != null) {
            line.append(" · ").append(KoreanTime.clock(measured));
        }
        if (map != null && map.optBoolean("delayed")) {
            line.append(" · 갱신 지연");
        } else if (measured != null) {
            boolean fresh = Duration.between(measured, Instant.now()).toMinutes() <= 60;
            line.append(fresh ? " · 최신" : " · 오래됨");
        }
        return line.toString();
    }

    private void renderFeedback() {
        if (me == null) {
            return;
        }
        boolean none = noRecommendation();
        boolean done = me.optBoolean("today_feedback_done");
        String chosen = KoreanTime.today().equals(storage.getString(FEEDBACK_DAY, ""))
                ? storage.getString(FEEDBACK_FEEL, "") : "";
        for (int i = 0; i < FEELS.length; i++) {
            Button button = feedbackButtons[i];
            boolean picked = done && FEELS[i].equals(chosen);
            boolean enabled = !none && !done && !sending;
            button.setBackground(Ui.pressable(picked
                    ? Ui.outlined(Palette.RED_TINT, Palette.RED, Ui.dp(this, 2), Ui.dp(this, 999))
                    : Ui.outlined(Palette.WHITE, 0xFFD5DAD9, Ui.dp(this, 1), Ui.dp(this, 999))));
            button.setTextColor(picked ? Palette.RED : Palette.INK);
            button.setTypeface(picked ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
            button.setEnabled(enabled);
            button.setAlpha(enabled || picked ? 1f : 0.5f);
        }
        if (done) {
            feedbackReward.setText("+20P 받음");
            feedbackReward.setTextColor(Palette.OK_TEXT);
            feedbackReward.setCompoundDrawablesRelative(
                    Icons.of(this, Icons.Type.CHECK, Palette.OK_TEXT, 14), null, null, null);
            feedbackNote.setText("오늘 피드백을 보냈어요 · 피드백은 하루 1번");
            feedbackNote.setVisibility(View.VISIBLE);
        } else {
            feedbackReward.setText("+20P");
            feedbackReward.setTextColor(Palette.RED);
            feedbackReward.setCompoundDrawablesRelative(null, null, null, null);
            feedbackNote.setText(none ? "센서 값이 없어 지금은 피드백을 보낼 수 없어요" : "");
            feedbackNote.setVisibility(none ? View.VISIBLE : View.GONE);
        }
    }

    private void sendFeedback(String feelCode) {
        if (recommendation == null || noRecommendation() || sending) {
            return;
        }
        String bandCode = Json.str(recommendation, "band");
        Double feelTemp = Json.num(recommendation, "feel_temp_c");
        String token = Session.token(this);
        sending = true;
        renderFeedback();
        Async.run(this, () -> api.createFeedback(token, new JSONObject()
                .put("feel", feelCode).put("band", bandCode).put("feel_temp_c", feelTemp)), result -> {
            sending = false;
            storage.edit().putString(FEEDBACK_DAY, KoreanTime.today()).putString(FEEDBACK_FEEL, feelCode).apply();
            Toast.makeText(this, "피드백을 반영했어요 · +" + result.optInt("points_earned", 20) + "P",
                    Toast.LENGTH_SHORT).show();
            load(token);
        }, error -> {
            if (Session.restartIfUnauthorized(this, error)) {
                return;
            }
            sending = false;
            if ("FEEDBACK_ALREADY_DONE".equals(ErrorText.code(error))) {
                try {
                    me.put("today_feedback_done", true);
                } catch (JSONException ignored) {
                    // Keeps the previous state; the next refresh reads it from A3.
                }
            }
            Ui.status(status, ErrorText.forError(error));
            renderFeedback();
        });
    }

    private void renderCollect() {
        boolean pending = new CollectionUpload(storage, api).hasPending();
        boolean capReached = me != null && me.optInt("daily_cap", 300) > 0
                && me.optInt("today_collect_points") >= me.optInt("daily_cap", 300);
        String label = pending ? "수집 업로드 다시 시도"
                : capReached ? "근처 센서에서 수집하기 · 오늘 적립 완료" : "근처 센서에서 수집하기 · +100P";
        collect.setText(label);
        collectHint.setOnClickListener(null);
        collectHint.setClickable(false);

        String hint = null;
        boolean show;
        if (Session.isMockServer() || pending) {
            show = true;
        } else if (!DeviceLocation.hasPrecisePermission(this)) {
            show = false;
            hint = "정확한 위치를 허용하면 근처 센서를 찾아 수집 버튼을 보여 드려요 ›";
            collectHint.setOnClickListener(view -> requestPermissions(new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION},
                    LOCATION_REQUEST));
        } else if (!DeviceLocation.servicesOn(this)) {
            show = false;
            hint = "위치 서비스를 켜면 근처 센서를 찾을 수 있어요";
        } else if (location == null) {
            show = false;
            hint = "현재 위치를 확인하지 못해 수집 버튼을 숨겼어요 · 다시 찾기 ›";
            collectHint.setOnClickListener(view -> refresh());
        } else if (map == null) {
            show = false;
            hint = "센서 위치를 불러오지 못해 수집 버튼을 숨겼어요";
        } else {
            double nearest = NearbySensors.nearestM(location.getLatitude(), location.getLongitude(), sensors(map));
            show = NearbySensors.isNearby(nearest);
            if (!show) {
                hint = Math.round(NearbySensors.RADIUS_M) + "m 안에 센서가 없어요 · 지도에서 센서 위치 보기 ›";
                collectHint.setOnClickListener(view -> BottomTabs.open(this, BottomTabs.Tab.MAP));
            }
        }
        collect.setVisibility(show ? View.VISIBLE : View.GONE);
        collectHint.setText(hint == null ? "" : hint);
        collectHint.setVisibility(hint == null ? View.GONE : View.VISIBLE);
    }

    private static double[][] sensors(JSONObject map) {
        JSONArray list = Json.array(map, "sensors");
        double[][] coordinates = new double[list.length()][];
        int count = 0;
        for (int i = 0; i < list.length(); i++) {
            JSONObject sensor = list.optJSONObject(i);
            Double lat = Json.num(sensor, "lat");
            Double lng = Json.num(sensor, "lng");
            if (lat != null && lng != null) {
                coordinates[count++] = new double[]{lat, lng};
            }
        }
        double[][] valid = new double[count][];
        System.arraycopy(coordinates, 0, valid, 0, count);
        return valid;
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        if (requestCode == LOCATION_REQUEST) {
            locationLookup.finish();
            refresh();
        }
    }
}
