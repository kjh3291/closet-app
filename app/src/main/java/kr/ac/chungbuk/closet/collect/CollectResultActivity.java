package kr.ac.chungbuk.closet.collect;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import kr.ac.chungbuk.closet.R;
import kr.ac.chungbuk.closet.ble.LabUpload;
import kr.ac.chungbuk.closet.ui.AssetImages;
import kr.ac.chungbuk.closet.ui.Bands;
import kr.ac.chungbuk.closet.ui.BottomTabs;
import kr.ac.chungbuk.closet.ui.Format;
import kr.ac.chungbuk.closet.ui.Icons;
import kr.ac.chungbuk.closet.ui.Json;
import kr.ac.chungbuk.closet.ui.KoreanTime;
import kr.ac.chungbuk.closet.ui.Palette;
import kr.ac.chungbuk.closet.ui.ProgressLine;
import kr.ac.chungbuk.closet.ui.ScreenFrame;
import kr.ac.chungbuk.closet.ui.Ui;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.time.Instant;

/**
 * U5 수집 결과. Shows only a saved collection: the CollectResult that U4 passes (public fields and
 * serverResponse()). A 201 with 0P is still a saved collection; the reason comes from points_reason.
 */
public final class CollectResultActivity extends Activity {
    private static final String EXTRA_SENSOR_ID = "kr.ac.chungbuk.closet.collect.SENSOR_ID";
    private static final String EXTRA_SENSOR_NAME = "kr.ac.chungbuk.closet.collect.SENSOR_NAME";
    private static final String EXTRA_TEMPERATURE = "kr.ac.chungbuk.closet.collect.TEMPERATURE";
    private static final String EXTRA_ECO2 = "kr.ac.chungbuk.closet.collect.ECO2";
    private static final String EXTRA_MEASURED_AT = "kr.ac.chungbuk.closet.collect.MEASURED_AT";
    private static final String EXTRA_RSSI = "kr.ac.chungbuk.closet.collect.RSSI";
    private static final String EXTRA_LAB_STATUS = "kr.ac.chungbuk.closet.collect.LAB_STATUS";
    private static final String EXTRA_LAB_RETRIES = "kr.ac.chungbuk.closet.collect.LAB_RETRIES";
    private static final String EXTRA_RESPONSE = "kr.ac.chungbuk.closet.collect.RESPONSE";

    public static Intent intent(Context context, CollectResult result) {
        String response;
        try {
            response = result.serverResponse().toString();
        } catch (JSONException e) {
            response = "{}";
        }
        return new Intent(context, CollectResultActivity.class)
                .putExtra(EXTRA_SENSOR_ID, result.sensorId)
                .putExtra(EXTRA_SENSOR_NAME, result.sensorName)
                .putExtra(EXTRA_TEMPERATURE, result.temperatureC)
                .putExtra(EXTRA_ECO2, result.eco2Ppm)
                .putExtra(EXTRA_MEASURED_AT, result.measuredAt.toString())
                .putExtra(EXTRA_RSSI, result.rssi)
                .putExtra(EXTRA_LAB_STATUS, result.labStatus.name())
                .putExtra(EXTRA_LAB_RETRIES, result.labRetries)
                .putExtra(EXTRA_RESPONSE, response);
    }

    /** points_reason → why the collection earned 0P. */
    static String zeroPointReason(String reason, int dailyCap) {
        if ("SAME_SENSOR_WITHIN_HOUR".equals(reason)) return "같은 센서는 1시간 뒤에 다시 포인트를 받아요";
        if ("DAILY_CAP".equals(reason)) return "오늘 받을 수 있는 " + Format.points(dailyCap) + "를 다 채웠어요";
        return "이번 수집은 포인트가 적립되지 않았어요";
    }

    static String labMessage(String status, int retries, String unknown) {
        LabUpload.Status value;
        try {
            value = LabUpload.Status.valueOf(status);
        } catch (IllegalArgumentException | NullPointerException e) {
            value = LabUpload.Status.UNKNOWN;
        }
        switch (value) {
            case SENT: return "연구실 전송 완료";
            case FAILED: return "연구실 전송 실패 (재시도 " + retries + "회)";
            case UNCONFIGURED: return "연구실 전송 설정 대기";
            default: return unknown;
        }
    }

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Intent intent = getIntent();
        JSONObject response;
        try {
            response = new JSONObject(intent.getStringExtra(EXTRA_RESPONSE) == null
                    ? "{}" : intent.getStringExtra(EXTRA_RESPONSE));
        } catch (JSONException e) {
            response = new JSONObject();
        }
        String sensorName = Json.str(response, "sensor_name");
        if (sensorName == null) {
            sensorName = intent.getStringExtra(EXTRA_SENSOR_NAME);
        }
        Double temperature = Json.num(response, "temperature_c");
        if (temperature == null) {
            temperature = intent.getDoubleExtra(EXTRA_TEMPERATURE, 0);
        }

        ScreenFrame frame = ScreenFrame.install(this, null, 300, true);
        buildHero(frame.heroContent, response, sensorName, temperature);
        buildCard(frame.card, intent, response);
    }

    private void buildHero(FrameLayout hero, JSONObject response, String sensorName, double temperature) {
        LinearLayout column = Ui.column(this);
        hero.addView(column, new FrameLayout.LayoutParams(Ui.MATCH, Ui.MATCH));
        TextView done = Ui.heroText(this, "수집 저장 완료", 13, true);
        done.setCompoundDrawablesRelative(Icons.of(this, Icons.Type.CHECK, Palette.WHITE, 16), null, null, null);
        done.setCompoundDrawablePadding(Ui.dp(this, 6));
        done.setGravity(Gravity.CENTER_VERTICAL);
        column.addView(done);
        TextView name = Ui.heroText(this, sensorName == null ? "센서" : sensorName, 20, true);
        name.setCompoundDrawablesRelative(Icons.of(this, Icons.Type.PIN, Palette.WHITE, 18), null, null, null);
        name.setCompoundDrawablePadding(Ui.dp(this, 6));
        name.setGravity(Gravity.CENTER_VERTICAL);
        column.addView(Ui.top(this, name, 14));
        column.addView(Ui.top(this, Ui.heroText(this, "수집 기온", 13, true), 14));
        TextView value = Ui.heroText(this, Format.temp(temperature), 64, false);
        value.setTypeface(Ui.black());
        value.setIncludeFontPadding(false);
        column.addView(value);
        Double feel = Json.num(response, "feel_temp_c");
        String band = Json.str(response, "band");
        if (feel != null) {
            column.addView(Ui.top(this, Ui.heroText(this, "내 체감 " + Format.temp(feel), 14, false), 8));
        }
        if (band != null) {
            TextView chip = Ui.chip(this, Bands.label(band), Bands.color(band), Palette.WHITE);
            LinearLayout.LayoutParams params = Ui.lp(Ui.WRAP, Ui.WRAP);
            params.topMargin = Ui.dp(this, 10);
            column.addView(chip, params);
        }
    }

    private void buildCard(LinearLayout card, Intent intent, JSONObject response) {
        String lab = labMessage(intent.getStringExtra(EXTRA_LAB_STATUS), intent.getIntExtra(EXTRA_LAB_RETRIES, 0),
                getString(R.string.lab_result_unknown));
        boolean labOk = LabUpload.Status.SENT.name().equals(intent.getStringExtra(EXTRA_LAB_STATUS));
        TextView labView = Ui.chip(this, "저장 완료 · " + lab, labOk ? Palette.OK_TEXT : Palette.WARN_TEXT,
                labOk ? Palette.OK_BG : Palette.WARN_BG);
        card.addView(labView, Ui.lp(Ui.WRAP, Ui.WRAP));

        int earned = response.optInt("points_earned");
        LinearLayout pointsRow = Ui.row(this);
        pointsRow.setBackground(Ui.round(earned > 0 ? Palette.RED_TINT : Palette.SURFACE, Ui.dp(this, 14)));
        pointsRow.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 14));
        LinearLayout pointTexts = Ui.column(this);
        pointTexts.addView(Ui.text(this, "적립 포인트", 12, Palette.MUTED, false));
        pointTexts.addView(Ui.text(this, earned > 0 ? "수집 보상을 받았어요"
                : zeroPointReason(Json.str(response, "points_reason"), response.optInt("daily_cap", 300)), 14, Palette.INK, true));
        pointsRow.addView(pointTexts, Ui.weighted(1));
        TextView pointValue = Ui.text(this, Format.signedPoints(earned), 28, earned > 0 ? Palette.RED : Palette.MUTED,
                true);
        pointValue.setTypeface(Ui.black());
        pointsRow.addView(pointValue);
        card.addView(Ui.top(this, pointsRow, 14));

        int today = response.optInt("today_collect_points");
        int cap = response.optInt("daily_cap", 300);
        LinearLayout todayRow = Ui.row(this);
        todayRow.addView(Ui.text(this, "오늘 수집 적립", 13, Palette.INK, true), Ui.weighted(1));
        todayRow.addView(Ui.text(this, today + " / " + Format.points(cap), 13, Palette.MUTED, false));
        card.addView(Ui.top(this, todayRow, 16));
        ProgressLine bar = new ProgressLine(this);
        bar.setFraction(cap <= 0 ? 0 : today / (float) cap);
        card.addView(bar, Ui.lp(Ui.MATCH, Ui.dp(this, 8)));
        Ui.top(this, bar, 8);
        if (response.has("balance")) {
            card.addView(Ui.top(this, Ui.text(this, "내 포인트 " + Format.points(response.optInt("balance")),
                    13, Palette.MUTED, false), 8));
        }

        JSONArray newItems = Json.array(response, "new_items");
        if (newItems.length() > 0) {
            LinearLayout box = Ui.column(this);
            box.setBackground(Ui.outlined(Palette.WHITE, Palette.RED, Ui.dp(this, 2), Ui.dp(this, 14)));
            box.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 14));
            TextView title = Ui.text(this, "새 의복을 받았어요!", 15, Palette.DARK_RED, true);
            title.setCompoundDrawablesRelative(Icons.of(this, Icons.Type.GIFT, Palette.RED, 18), null, null, null);
            title.setCompoundDrawablePadding(Ui.dp(this, 6));
            title.setGravity(Gravity.CENTER_VERTICAL);
            box.addView(title);
            for (int i = 0; i < newItems.length(); i++) {
                JSONObject item = newItems.optJSONObject(i);
                if (item == null) {
                    continue;
                }
                LinearLayout row = Ui.row(this);
                ImageView image = new ImageView(this);
                image.setScaleType(ImageView.ScaleType.FIT_CENTER);
                image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                Bitmap thumbnail = AssetImages.thumbnail(this, Json.str(item, "item_id"));
                if (thumbnail != null) {
                    image.setImageBitmap(thumbnail);
                } else {
                    image.setImageDrawable(Icons.of(this, Icons.Type.SHIRT, Palette.MUTED, 28));
                }
                row.addView(image, Ui.lp(Ui.dp(this, 48), Ui.dp(this, 48)));
                TextView name = Ui.text(this, item.optString("name"), 15, Palette.INK, true);
                name.setPadding(Ui.dp(this, 12), 0, 0, 0);
                row.addView(name, Ui.weighted(1));
                box.addView(Ui.top(this, row, 10));
            }
            card.addView(Ui.top(this, box, 18));
        }

        Instant measured;
        try {
            measured = Instant.parse(intent.getStringExtra(EXTRA_MEASURED_AT));
        } catch (RuntimeException e) {
            measured = null;
        }
        card.addView(Ui.top(this, Ui.text(this, (measured == null ? "" : KoreanTime.clock(measured) + " 측정 · ")
                + "신호 " + intent.getIntExtra(EXTRA_RSSI, 0) + "dBm · eCO2 " + intent.getIntExtra(EXTRA_ECO2, 0)
                + "ppm · " + intent.getStringExtra(EXTRA_SENSOR_ID), 12, Palette.MUTED, false), 16));

        card.addView(Ui.filler(this));
        if (newItems.length() > 0) {
            Button closet = Ui.primary(this, "옷장에서 입어 보기");
            closet.setOnClickListener(view -> BottomTabs.open(this, BottomTabs.Tab.CLOSET));
            card.addView(Ui.top(this, closet, 16));
        }
        Button home = newItems.length() > 0 ? Ui.secondary(this, "홈으로") : Ui.primary(this, "홈으로");
        home.setOnClickListener(view -> BottomTabs.home(this));
        card.addView(Ui.top(this, home, 8));
    }
}
