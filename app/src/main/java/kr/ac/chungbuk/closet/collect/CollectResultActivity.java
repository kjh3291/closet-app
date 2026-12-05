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
import kr.ac.chungbuk.closet.home.PointCooldown;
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
        if (savedInstanceState == null && response.optInt("points_earned") > 0) {
            // The map words its collect button with the time left until this sensor pays again.
            PointCooldown.recordEarned(this, intent.getStringExtra(EXTRA_SENSOR_ID), System.currentTimeMillis());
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
        TextView done = Ui.heroPill(this, "수집 저장 완료", Icons.Type.CHECK);
        done.setMinHeight(Ui.dp(this, 32));
        done.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        column.addView(done, Ui.lp(Ui.WRAP, Ui.WRAP));
        TextView name = Ui.heroText(this, sensorName == null ? "센서" : sensorName, 22, true);
        name.setCompoundDrawablesRelative(Icons.of(this, Icons.Type.PIN, Palette.WHITE, 18), null, null, null);
        name.setCompoundDrawablePadding(Ui.dp(this, 6));
        name.setGravity(Gravity.CENTER_VERTICAL);
        column.addView(Ui.top(this, name, 14));
        column.addView(Ui.top(this, Ui.heroText(this, "수집 기온", 14, true), 16));
        TextView value = Ui.heroText(this, Format.temp(temperature), 72, false);
        value.setTypeface(Ui.black());
        value.setIncludeFontPadding(false);
        value.setLetterSpacing(-0.03f);
        value.setShadowLayer(Ui.dp(this, 12), 0, Ui.dp(this, 2), 0x52000000);
        column.addView(Ui.top(this, value, 2));
        Double feel = Json.num(response, "feel_temp_c");
        String band = Json.str(response, "band");
        LinearLayout feelRow = Ui.row(this);
        if (feel != null) {
            feelRow.addView(Ui.heroText(this, "내 체감 " + Format.temp(feel), 15, true));
        }
        if (band != null) {
            TextView chip = Ui.chip(this, Bands.range(band), Bands.color(band), Palette.WHITE);
            chip.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            LinearLayout.LayoutParams params = Ui.lp(Ui.WRAP, Ui.WRAP);
            if (feel != null) {
                params.setMarginStart(Ui.dp(this, 8));
            }
            feelRow.addView(chip, params);
        }
        if (feelRow.getChildCount() > 0) {
            column.addView(Ui.top(this, feelRow, 10));
        }
    }

    /** One label and value line of the sensor details, with an optional plain explanation under it. */
    private View detailRow(String label, String value, String help) {
        LinearLayout row = Ui.column(this);
        row.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 12));
        LinearLayout line = Ui.row(this);
        line.addView(Ui.text(this, label, 14, Palette.MUTED, false), Ui.weighted(1));
        line.addView(Ui.text(this, value, 15, Palette.INK, true));
        row.addView(line);
        if (help != null) {
            row.addView(Ui.top(this, Ui.caption(this, help), 4));
        }
        return row;
    }

    /** Bluetooth signal in words. The server refuses collections under -80 dBm (WEAK_SIGNAL). */
    static String signalLabel(int rssi) {
        if (rssi >= -65) return "강함";
        if (rssi >= -75) return "보통";
        return "약함";
    }

    /** eCO2 in words, using the common indoor ventilation guide (1,000 ppm). */
    static String airLabel(int ppm) {
        if (ppm < 800) return "좋음";
        if (ppm <= 1000) return "보통";
        if (ppm < 2000) return "환기 필요";
        return "나쁨";
    }

    private void buildCard(LinearLayout card, Intent intent, JSONObject response) {
        String lab = labMessage(intent.getStringExtra(EXTRA_LAB_STATUS), intent.getIntExtra(EXTRA_LAB_RETRIES, 0),
                getString(R.string.lab_result_unknown));
        boolean labOk = LabUpload.Status.SENT.name().equals(intent.getStringExtra(EXTRA_LAB_STATUS));
        TextView labView = Ui.chip(this, "저장 완료 · " + lab, labOk ? Ui.Tone.OK : Ui.Tone.WARN);
        labView.setCompoundDrawablesRelative(Icons.of(this, labOk ? Icons.Type.CHECK : Icons.Type.ALERT,
                labOk ? Palette.OK_TEXT : Palette.WARN_TEXT, 14), null, null, null);
        labView.setCompoundDrawablePadding(Ui.dp(this, 6));
        labView.setPadding(Ui.dp(this, 10), Ui.dp(this, 7), Ui.dp(this, 12), Ui.dp(this, 7));
        card.addView(labView, Ui.lp(Ui.WRAP, Ui.WRAP));

        // Receipt: what this collection earned, with the reason when it is 0P.
        int earned = response.optInt("points_earned");
        LinearLayout pointsRow = Ui.row(this);
        pointsRow.setBackground(Ui.round(earned > 0 ? Palette.RED_TINT : Palette.SURFACE, Ui.dp(this, Ui.R_BLOCK)));
        pointsRow.setPadding(Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 18), Ui.dp(this, 16));
        LinearLayout pointTexts = Ui.column(this);
        pointTexts.addView(Ui.caption(this, "적립 포인트"));
        TextView reason = Ui.text(this, earned > 0 ? "수집 보상을 받았어요"
                : zeroPointReason(Json.str(response, "points_reason"), response.optInt("daily_cap", 300)), 15, Palette.INK, true);
        pointTexts.addView(Ui.top(this, reason, 2));
        pointsRow.addView(pointTexts, Ui.weighted(1));
        TextView pointValue = Ui.reading(this, Format.signedPoints(earned), 40,
                earned > 0 ? Palette.RED : Palette.MUTED);
        LinearLayout.LayoutParams valueParams = Ui.lp(Ui.WRAP, Ui.WRAP);
        valueParams.setMarginStart(Ui.dp(this, 12));
        pointsRow.addView(pointValue, valueParams);
        card.addView(Ui.top(this, pointsRow, 16));

        int today = response.optInt("today_collect_points");
        int cap = response.optInt("daily_cap", 300);
        LinearLayout todayRow = Ui.row(this);
        todayRow.addView(Ui.text(this, "오늘 수집 적립", 15, Palette.INK, true), Ui.weighted(1));
        todayRow.addView(Ui.reading(this, today + " / " + Format.points(cap), 17, Palette.INK));
        card.addView(Ui.top(this, todayRow, 24));
        ProgressLine bar = new ProgressLine(this);
        bar.setSegments(cap > 0 && cap % 100 == 0 ? Math.min(10, cap / 100) : 1);
        bar.setFraction(cap <= 0 ? 0 : today / (float) cap);
        card.addView(bar, Ui.lp(Ui.MATCH, Ui.dp(this, 10)));
        Ui.top(this, bar, 10);
        if (response.has("balance")) {
            card.addView(Ui.top(this, Ui.caption(this, "내 포인트 " + Format.points(response.optInt("balance"))), 8));
        }

        JSONArray newItems = Json.array(response, "new_items");
        if (newItems.length() > 0) {
            LinearLayout box = Ui.column(this);
            box.setBackground(Ui.outlined(Palette.RED_TINT, Palette.RED_LINE, Math.max(1, Ui.dp(this, 1)),
                    Ui.dp(this, Ui.R_BLOCK)));
            box.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 16));
            TextView title = Ui.text(this, "새 의복을 받았어요!", 16, Palette.DARK_RED, true);
            title.setCompoundDrawablesRelative(Icons.of(this, Icons.Type.GIFT, Palette.RED, 20), null, null, null);
            title.setCompoundDrawablePadding(Ui.dp(this, 8));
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
                image.setBackground(Ui.round(Palette.WHITE, Ui.dp(this, 14)));
                int pad = Ui.dp(this, 6);
                image.setPadding(pad, pad, pad, pad);
                image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                Bitmap thumbnail = AssetImages.thumbnail(this, Json.str(item, "item_id"));
                if (thumbnail != null) {
                    image.setImageBitmap(thumbnail);
                } else {
                    image.setImageDrawable(Icons.of(this, Icons.Type.SHIRT, Palette.MUTED, 28));
                }
                row.addView(image, Ui.lp(Ui.dp(this, 56), Ui.dp(this, 56)));
                TextView name = Ui.text(this, item.optString("name"), 16, Palette.INK, true);
                name.setPadding(Ui.dp(this, 14), 0, 0, 0);
                row.addView(name, Ui.weighted(1));
                box.addView(Ui.top(this, row, 12));
            }
            card.addView(Ui.top(this, box, 24));
        }

        Instant measured;
        try {
            measured = Instant.parse(intent.getStringExtra(EXTRA_MEASURED_AT));
        } catch (RuntimeException e) {
            measured = null;
        }
        // What the sensor sent, in words a student can read; the raw numbers stay for anyone checking.
        card.addView(Ui.top(this, Ui.sectionTitle(this, "센서가 보낸 측정 정보"), 28));
        LinearLayout details = Ui.column(this);
        details.setBackground(Ui.round(Palette.SURFACE, Ui.dp(this, Ui.R_BLOCK)));
        details.setPadding(Ui.dp(this, 16), Ui.dp(this, 4), Ui.dp(this, 16), Ui.dp(this, 4));
        int rssi = intent.getIntExtra(EXTRA_RSSI, 0);
        int eco2 = intent.getIntExtra(EXTRA_ECO2, 0);
        if (measured != null) {
            details.addView(detailRow("측정 시각", KoreanTime.clock(measured), "센서가 값을 잰 시각"));
            details.addView(Ui.divider(this));
        }
        details.addView(detailRow("신호 세기", signalLabel(rssi) + " · " + rssi + "dBm",
                "센서와 폰 사이 블루투스 신호예요. -80dBm보다 약하면 수집되지 않아요."));
        details.addView(Ui.divider(this));
        details.addView(detailRow("공기 질", airLabel(eco2) + " · " + eco2 + "ppm",
                "실내 이산화탄소(eCO2) 추정치예요. 1,000ppm을 넘으면 환기가 필요해요."));
        details.addView(Ui.divider(this));
        details.addView(detailRow("센서 번호", String.valueOf(intent.getStringExtra(EXTRA_SENSOR_ID)), null));
        card.addView(Ui.top(this, details, 10));

        card.addView(Ui.filler(this));
        if (newItems.length() > 0) {
            Button closet = Ui.primary(this, "옷장에서 입어 보기");
            closet.setOnClickListener(view -> BottomTabs.open(this, BottomTabs.Tab.CLOSET));
            card.addView(Ui.top(this, closet, 24));
        }
        Button home = newItems.length() > 0 ? Ui.secondary(this, "홈으로") : Ui.primary(this, "홈으로");
        home.setOnClickListener(view -> BottomTabs.home(this));
        card.addView(Ui.top(this, home, newItems.length() > 0 ? 8 : 24));
    }
}
