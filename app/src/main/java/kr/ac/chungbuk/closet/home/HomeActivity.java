package kr.ac.chungbuk.closet.home;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Typeface;
import android.location.Location;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import kr.ac.chungbuk.closet.MainActivity;
import kr.ac.chungbuk.closet.api.ClosetApi;
import kr.ac.chungbuk.closet.closet.Clothes;
import kr.ac.chungbuk.closet.onboarding.StartRoute;
import kr.ac.chungbuk.closet.ui.AssetImages;
import kr.ac.chungbuk.closet.ui.Async;
import kr.ac.chungbuk.closet.ui.AvatarView;
import kr.ac.chungbuk.closet.ui.Bands;
import kr.ac.chungbuk.closet.ui.BottomTabs;
import kr.ac.chungbuk.closet.ui.ProgressLine;
import kr.ac.chungbuk.closet.ui.ErrorText;
import kr.ac.chungbuk.closet.ui.Format;
import kr.ac.chungbuk.closet.ui.Icons;
import kr.ac.chungbuk.closet.ui.Json;
import kr.ac.chungbuk.closet.ui.KoreanTime;
import kr.ac.chungbuk.closet.ui.Palette;
import kr.ac.chungbuk.closet.ui.ScreenCache;
import kr.ac.chungbuk.closet.ui.ScreenFrame;
import kr.ac.chungbuk.closet.ui.Session;
import kr.ac.chungbuk.closet.ui.Sheet;
import kr.ac.chungbuk.closet.ui.Ui;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** U2 홈: 체감 기온 히어로, 오늘의 추천, 피드백(A7), 맞춤 요청·수집 진입 (A3, A4, A5, A7). */
public final class HomeActivity extends Activity {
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
    private LinearLayout todayCollect;
    private TextView todayCollectValue;
    private ProgressLine todayCollectBar;
    private final ImageView[] outfitImages = new ImageView[4];
    private LinearLayout advice;
    private TextView message;
    private TextView feedbackReward;
    private TextView feedbackNote;
    private final Button[] feedbackButtons = new Button[3];

    private JSONObject me;
    private JSONObject recommendation;
    private JSONObject map;
    private Location location;
    private final LocationLookupGate locationLookup = new LocationLookupGate();
    private boolean sending;
    private int generation;
    /** The hero reading and the card arrive once, after the first load. */
    private boolean arrived;
    /** A notice (pendingNotice or the 자주 가는 곳 one) was shown on this screen already. */
    private boolean noticeShown;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        storage = Session.storage(this);
        api = Session.api();
        build();
        CampusMap.preload(this); // the map tab's background, read before the user opens it
        // Opened again while the app runs (for example after setup): show the last result at once, the
        // refresh in onResume follows. Otherwise cover the card until the first result arrives.
        JSONObject[] last = ScreenCache.get(this, ScreenCache.HOME, JSONObject[].class);
        if (last != null && Json.array(last[0], "styles").length() > 0) {
            me = last[0];
            recommendation = last[1];
            map = last[2];
            render();
        } else {
            // The loading cover hides only the card; keep the avatar out of the hero too, so it does not
            // stand there without the recommended outfit until the first result arrives.
            avatar.setVisibility(View.INVISIBLE);
            frame.showLoading();
        }
    }

    /** Message to show once when the home next appears (U1/U10 "설정을 저장했어요."). */
    private static CharSequence pendingNotice;

    public static void noticeOnOpen(CharSequence message) {
        pendingNotice = message;
    }

    @Override protected void onResume() {
        super.onResume();
        frame.refreshBackground();
        refresh();
        if (pendingNotice != null) {
            CharSequence message = pendingNotice;
            pendingNotice = null;
            noticeShown = true;
            frame.card.post(() -> frame.notice(message, 0));
        }
    }

    private void build() {
        frame = ScreenFrame.install(this, BottomTabs.Tab.HOME, 330, true);
        buildHero(frame.heroContent);
        buildCard(frame.card);
    }

    private void buildHero(FrameLayout hero) {
        // Avatar first so the temperature text stays on top if a wide value reaches it.
        avatar = new AvatarView(this);
        FrameLayout.LayoutParams avatarParams = new FrameLayout.LayoutParams(
                Ui.dp(this, 168), Ui.dp(this, 202), Gravity.BOTTOM | Gravity.END);
        avatarParams.bottomMargin = -Ui.dp(this, 8);
        avatarParams.setMarginEnd(-Ui.dp(this, 8));
        hero.addView(avatar, avatarParams);

        LinearLayout column = Ui.column(this);
        hero.addView(column, new FrameLayout.LayoutParams(Ui.MATCH, Ui.MATCH));

        LinearLayout top = Ui.row(this);
        date = Ui.heroText(this, KoreanTime.date(Instant.now()), 14, false);
        date.setTypeface(Ui.medium());
        top.addView(date, Ui.weighted(1));
        points = Ui.heroPill(this, "", Icons.Type.COINS);
        points.setTypeface(Ui.numeric());
        points.setTextSize(15);
        points.setOnClickListener(view -> BottomTabs.open(this, BottomTabs.Tab.POINTS));
        top.addView(points);
        ImageButton gear = new ImageButton(this);
        gear.setImageDrawable(Icons.of(this, Icons.Type.GEAR, Palette.WHITE, 20));
        int gearInset = Ui.dp(this, 3);
        gear.setBackground(Ui.pressable(new android.graphics.drawable.InsetDrawable(
                Ui.round(0x40000000, Ui.dp(this, 999)), gearInset), 0x33FFFFFF));
        gear.setContentDescription("설정");
        gear.setOnClickListener(view -> startActivity(MainActivity.intent(this, MainActivity.SCREEN_SETTINGS)));
        LinearLayout.LayoutParams gearParams = Ui.lp(Ui.dp(this, 48), Ui.dp(this, 48));
        gearParams.setMarginStart(Ui.dp(this, 6));
        top.addView(gear, gearParams);
        column.addView(top);

        source = Ui.heroText(this, "", 13, false);
        source.setCompoundDrawablesRelative(Icons.of(this, Icons.Type.PIN, Palette.WHITE, 14), null, null, null);
        source.setCompoundDrawablePadding(Ui.dp(this, 5));
        source.setGravity(Gravity.CENTER_VERTICAL);
        source.setSingleLine(true);
        source.setEllipsize(android.text.TextUtils.TruncateAt.END);
        // A 자주 가는 곳 result opens the share and reason of each sensor (render() decides if it can).
        source.setOnClickListener(view -> showContributors());
        source.setClickable(false);
        column.addView(Ui.top(this, source, 4));

        LinearLayout feelLabel = Ui.row(this);
        TextView label = Ui.heroText(this, "내 체감 기온", 14, true);
        feelLabel.addView(label);
        band = Ui.chip(this, "", Palette.DARK_GRAY, Palette.WHITE);
        band.setTypeface(Typeface.DEFAULT_BOLD);
        LinearLayout.LayoutParams bandParams = Ui.lp(Ui.WRAP, Ui.WRAP);
        bandParams.setMarginStart(Ui.dp(this, 8));
        feelLabel.addView(band, bandParams);
        column.addView(Ui.top(this, feelLabel, 10));
        feel = Ui.heroText(this, "--℃", 80, false);
        feel.setTypeface(Ui.black());
        feel.setIncludeFontPadding(false);
        feel.setLetterSpacing(-0.03f);
        feel.setShadowLayer(Ui.dp(this, 12), 0, Ui.dp(this, 2), 0x52000000);
        column.addView(Ui.top(this, feel, 2));
        breakdown = Ui.heroText(this, "", 13, false);
        breakdown.setLineSpacing(0, 1.25f);
        breakdown.setMaxWidth(Ui.dp(this, 196));
        breakdown.setTextColor(0xF2FFFFFF);
        column.addView(Ui.top(this, breakdown, 8));
    }

    private void buildCard(LinearLayout card) {
        status = Ui.statusView(this);
        card.setPadding(card.getPaddingLeft(), Ui.dp(this, 20), card.getPaddingRight(), card.getPaddingBottom());
        card.addView(status, Ui.lp(Ui.MATCH, Ui.WRAP));
        Ui.top(this, status, 0);
        ((LinearLayout.LayoutParams) status.getLayoutParams()).bottomMargin = Ui.dp(this, 10);

        card.addView(Ui.sectionTitle(this, "오늘의 추천"));

        // The recommendation's own sentence comes first: it is the answer to "what do I wear".
        advice = Ui.row(this);
        advice.setGravity(Gravity.CENTER_VERTICAL); // the sentence sits level with the speech icon
        advice.setBackground(Ui.round(Palette.RED_TINT, Ui.dp(this, Ui.R_BLOCK)));
        advice.setPadding(Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 14), Ui.dp(this, 8));
        advice.addView(Ui.iconBadge(this, Icons.Type.CHAT, Palette.RED, Palette.WHITE, 28));
        message = Ui.text(this, "", 14, Palette.INK, false);
        message.setTypeface(Ui.medium());
        LinearLayout.LayoutParams messageParams = Ui.weighted(1);
        messageParams.setMarginStart(Ui.dp(this, 10));
        advice.addView(message, messageParams);
        advice.setVisibility(View.GONE);
        card.addView(Ui.top(this, advice, 10));

        // Four slots in one row: picture, slot and name, so the whole home fits on one phone screen.
        outfitGrid = Ui.column(this);
        LinearLayout line = Ui.row(this);
        line.setGravity(Gravity.TOP);
        for (int index = 0; index < Clothes.SLOTS.length; index++) {
            LinearLayout cell = Ui.column(this);
            cell.setGravity(Gravity.CENTER_HORIZONTAL);
            cell.setBackground(Ui.round(Palette.SURFACE, Ui.dp(this, 14)));
            cell.setPadding(Ui.dp(this, 4), Ui.dp(this, 8), Ui.dp(this, 4), Ui.dp(this, 8));
            ImageView image = new ImageView(this);
            image.setBackground(Ui.round(Palette.WHITE, Ui.dp(this, 10)));
            image.setScaleType(ImageView.ScaleType.FIT_CENTER);
            int pad = Ui.dp(this, 4);
            image.setPadding(pad, pad, pad, pad);
            image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            outfitImages[index] = image;
            cell.addView(image, Ui.lp(Ui.dp(this, 44), Ui.dp(this, 44)));
            TextView slotLabel = Ui.caption(this, Clothes.slotLabel(Clothes.SLOTS[index]));
            slotLabel.setGravity(Gravity.CENTER);
            cell.addView(Ui.top(this, slotLabel, 4));
            outfitNames[index] = Ui.text(this, "—", 13, Palette.INK, true);
            outfitNames[index].setGravity(Gravity.CENTER);
            outfitNames[index].setMaxLines(1);
            outfitNames[index].setEllipsize(android.text.TextUtils.TruncateAt.END);
            cell.addView(outfitNames[index]);
            LinearLayout.LayoutParams params = Ui.weighted(1);
            params.height = LinearLayout.LayoutParams.MATCH_PARENT;
            if (index > 0) {
                params.setMarginStart(Ui.dp(this, 6));
            }
            line.addView(cell, params);
        }
        outfitGrid.addView(line);
        card.addView(Ui.top(this, outfitGrid, 10));
        emptyOutfit = Ui.text(this, "지금은 계산할 수 있는 센서 값이 없어 추천이 없어요. 근처 센서에서 수집하면 바로 계산해요.",
                14, Palette.MUTED, false);
        emptyOutfit.setBackground(Ui.round(Palette.SURFACE, Ui.dp(this, Ui.R_BLOCK)));
        emptyOutfit.setPadding(Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16));
        emptyOutfit.setCompoundDrawablesRelative(Icons.of(this, Icons.Type.SIGNAL, Palette.MUTED, 20), null, null, null);
        emptyOutfit.setCompoundDrawablePadding(Ui.dp(this, 12));
        emptyOutfit.setGravity(Gravity.CENTER_VERTICAL);
        emptyOutfit.setVisibility(View.GONE);
        card.addView(Ui.top(this, emptyOutfit, 12));

        LinearLayout feedbackHeader = Ui.row(this);
        feedbackHeader.addView(Ui.sectionTitle(this, "오늘 옷차림 어땠어요?"), Ui.weighted(1));
        feedbackReward = Ui.chip(this, "+20P", Palette.RED, Palette.RED_TINT);
        feedbackReward.setCompoundDrawablePadding(Ui.dp(this, 4));
        feedbackHeader.addView(feedbackReward);
        card.addView(Ui.top(this, feedbackHeader, 20));
        LinearLayout feedbackRow = Ui.segmentTrack(this);
        for (int i = 0; i < FEELS.length; i++) {
            String feelCode = FEELS[i];
            String feelLabel = FEEL_LABELS[i];
            Button button = Ui.segment(this, feelLabel);
            button.setOnClickListener(view -> confirmFeedback(feelCode, feelLabel));
            feedbackButtons[i] = button;
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, Ui.dp(this, 48), 1f);
            if (i > 0) {
                params.setMarginStart(Ui.dp(this, 4));
            }
            feedbackRow.addView(button, params);
        }
        card.addView(Ui.top(this, feedbackRow, 8));
        feedbackNote = Ui.caption(this, "");
        feedbackNote.setVisibility(View.GONE);
        card.addView(Ui.top(this, feedbackNote, 6));

        LinearLayout request = Ui.row(this);
        request.setMinimumHeight(Ui.dp(this, 56));
        request.setPadding(Ui.dp(this, 10), Ui.dp(this, 6), Ui.dp(this, 14), Ui.dp(this, 6));
        request.setBackground(Ui.pressable(Ui.outlined(Palette.WHITE, Palette.LINE, Math.max(1, Ui.dp(this, 1)),
                Ui.dp(this, Ui.R_BLOCK))));
        request.addView(Ui.iconBadge(this, Icons.Type.SNOW, Palette.RED, Palette.RED_TINT, 36));
        LinearLayout requestTexts = Ui.column(this);
        requestTexts.setPadding(Ui.dp(this, 12), 0, Ui.dp(this, 8), 0);
        requestTexts.addView(Ui.text(this, "맞춤 요청 보내기", 15, Palette.INK, true));
        requestTexts.addView(Ui.caption(this, "추위·더위를 많이 탄다면 체감 기온 보정을 요청해요"));
        request.addView(requestTexts, Ui.weighted(1));
        request.addView(Ui.chevron(this, Palette.MUTED));
        request.setContentDescription("맞춤 요청 보내기, 추위·더위를 많이 탄다면");
        request.setOnClickListener(view -> startActivity(new Intent(this, RequestActivity.class)));
        card.addView(Ui.top(this, request, 16));

        // Today's collect points (A3), so the home still points to collecting now that the button lives
        // on the map. Tapping it opens the map, where the nearby sensors carry the collect button.
        todayCollect = Ui.row(this);
        todayCollect.setMinimumHeight(Ui.dp(this, 56));
        todayCollect.setPadding(Ui.dp(this, 10), Ui.dp(this, 6), Ui.dp(this, 14), Ui.dp(this, 6));
        todayCollect.setBackground(Ui.pressable(Ui.outlined(Palette.WHITE, Palette.LINE, Math.max(1, Ui.dp(this, 1)),
                Ui.dp(this, Ui.R_BLOCK))));
        todayCollect.addView(Ui.iconBadge(this, Icons.Type.PIN, Palette.RED, Palette.RED_TINT, 36));
        LinearLayout collectTexts = Ui.column(this);
        collectTexts.setPadding(Ui.dp(this, 12), 0, Ui.dp(this, 10), 0);
        LinearLayout collectTitle = Ui.row(this);
        collectTitle.addView(Ui.text(this, "오늘 수집 적립", 15, Palette.INK, true), Ui.weighted(1));
        todayCollectValue = Ui.reading(this, "", 15, Palette.INK);
        collectTitle.addView(todayCollectValue);
        collectTexts.addView(collectTitle);
        todayCollectBar = new ProgressLine(this);
        collectTexts.addView(todayCollectBar, Ui.lp(Ui.MATCH, Ui.dp(this, 6)));
        Ui.top(this, todayCollectBar, 6);
        todayCollect.addView(collectTexts, Ui.weighted(1));
        todayCollect.addView(Ui.chevron(this, Palette.MUTED));
        todayCollect.setOnClickListener(view -> BottomTabs.open(this, BottomTabs.Tab.MAP));
        todayCollect.setVisibility(View.GONE);
        card.addView(Ui.top(this, todayCollect, 10));

        card.addView(Ui.filler(this));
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
                sensors = null; // The home still works without the map; only the delay note is skipped.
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
            ScreenCache.put(this, ScreenCache.HOME, result);
            frame.hideLoading();
            Ui.status(status, null);
            render();
            noticePersonalOnce();
        }, error -> {
            if (Session.restartIfUnauthorized(this, error)) {
                return;
            }
            if (current != generation) {
                return;
            }
            frame.hideLoading();
            avatar.setVisibility(View.VISIBLE); // no outfit to wait for
            Ui.status(status, ErrorText.forError(error));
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
        String line = SourceText.line(src, none, map != null && map.optBoolean("delayed"), Instant.now());
        source.setText(line);
        boolean expandable = !none && SourceText.sheetTitle(src) != null;
        source.setClickable(expandable);
        source.setContentDescription(expandable ? line + ", 눌러서 센서별 비중 보기" : null);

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
            band.setText(Bands.range(bandCode)); // the range alone; the B1~B6 code means nothing to users
            band.setTextColor(Bands.color(bandCode));
        }

        Map<String, String> wearing = new LinkedHashMap<>();
        JSONArray outfit = Json.array(recommendation, "outfit");
        for (int i = 0; i < Clothes.SLOTS.length; i++) {
            outfitNames[i].setText("없음");
            outfitNames[i].setTextColor(Palette.MUTED);
            outfitImages[i].setImageDrawable(Icons.of(this, Icons.Type.SHIRT, Palette.LIGHT_GRAY, 24));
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
                    outfitNames[s].setTextColor(Palette.INK);
                    Bitmap thumbnail = AssetImages.thumbnail(this, itemId);
                    if (thumbnail != null) {
                        outfitImages[s].setImageBitmap(thumbnail);
                    }
                    wearing.put(slot, itemId);
                }
            }
        }
        avatar.setOutfit(wearing);
        outfitGrid.setVisibility(none ? View.GONE : View.VISIBLE);
        emptyOutfit.setVisibility(none ? View.VISIBLE : View.GONE);
        String advice = Json.str(recommendation, "message");
        message.setText(advice == null ? "" : advice);
        this.advice.setVisibility(none || advice == null || advice.isEmpty() ? View.GONE : View.VISIBLE);

        renderFeedback();
        renderTodayCollect();
        if (!arrived) {
            arrived = true;
            Ui.arrive(feel, 0);
            Ui.arrive(breakdown, 80);
            if (avatar.getVisibility() != View.VISIBLE) {
                avatar.setVisibility(View.VISIBLE);
                Ui.arrive(avatar, 40);
            }
            Ui.arrive(frame.card, 80);
        }
    }

    /** The contributors of a 자주 가는 곳 result: share, reading, reason and how old each value is. */
    private void showContributors() {
        JSONObject src = recommendation == null ? null : recommendation.optJSONObject("source");
        String title = noRecommendation() ? null : SourceText.sheetTitle(src);
        if (title == null) {
            return;
        }
        Sheet sheet = Sheet.create(this, title, "이 시간대에 자주 있던 곳일수록, 측정이 새것일수록 크게 반영해요");
        List<SourceText.Row> rows = SourceText.rows(src);
        for (int i = 0; i < rows.size(); i++) {
            SourceText.Row row = rows.get(i);
            LinearLayout item = Ui.column(this);
            item.addView(Ui.text(this, row.title, 15, Palette.INK, true));
            if (!row.detail.isEmpty()) {
                item.addView(Ui.top(this, Ui.caption(this, row.detail), 2));
            }
            item.setContentDescription(row.title + (row.detail.isEmpty() ? "" : ", " + row.detail));
            sheet.panel.addView(Ui.top(this, item, i == 0 ? 16 : 12));
        }
        sheet.actions(null, null, "닫기", null);
        sheet.show();
    }

    /**
     * Once per account set up before 자주 가는 곳 existed (no places_done), on a server that has them: say
     * that recommendations now follow the places found from the collection history. No opt-out (12/11).
     */
    private void noticePersonalOnce() {
        if (!PersonalPlaces.shouldNotify(storage.contains(StartRoute.PLACES_DONE),
                storage.getBoolean(PersonalPlaces.NOTICE_SHOWN, false),
                ClosetApi.favoriteSensorIds(me) != null, noticeShown)) {
            return;
        }
        noticeShown = true;
        storage.edit().putBoolean(PersonalPlaces.NOTICE_SHOWN, true).apply();
        frame.card.post(() -> frame.notice(PersonalPlaces.NOTICE, 0));
    }

    private void renderTodayCollect() {
        if (me == null) {
            todayCollect.setVisibility(View.GONE);
            return;
        }
        int earned = me.optInt("today_collect_points");
        int cap = me.optInt("daily_cap", 300);
        todayCollectValue.setText(earned + " / " + Format.points(cap));
        todayCollectBar.setSegments(cap > 0 && cap % 100 == 0 ? Math.min(10, cap / 100) : 1);
        todayCollectBar.setFraction(cap <= 0 ? 0 : earned / (float) cap);
        todayCollect.setContentDescription("오늘 수집 적립 " + earned + " / " + Format.points(cap) + ", 지도에서 수집하기");
        todayCollect.setVisibility(View.VISIBLE);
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
            Ui.segmentState(this, button, picked);
            if (picked) {
                button.setTextColor(Palette.RED);
            } else if (!enabled) {
                button.setTextColor(Palette.MUTED);
            }
            button.setEnabled(enabled);
            button.setAlpha(enabled || picked ? 1f : 0.5f);
        }
        if (done) {
            feedbackReward.setText("+20P 받음");
            feedbackReward.setTextColor(Palette.OK_TEXT);
            feedbackReward.setBackground(Ui.round(Palette.OK_BG, Ui.dp(this, 999)));
            feedbackReward.setCompoundDrawablesRelative(
                    Icons.of(this, Icons.Type.CHECK, Palette.OK_TEXT, 14), null, null, null);
            feedbackNote.setText("오늘 피드백을 보냈어요 · 피드백은 하루 1번");
            feedbackNote.setVisibility(View.VISIBLE);
        } else {
            feedbackReward.setText("+20P");
            feedbackReward.setTextColor(Palette.RED);
            feedbackReward.setBackground(Ui.round(Palette.RED_TINT, Ui.dp(this, 999)));
            feedbackReward.setCompoundDrawablesRelative(null, null, null, null);
            feedbackNote.setText(none ? "센서 값이 없어 지금은 피드백을 보낼 수 없어요" : "");
            feedbackNote.setVisibility(none ? View.VISIBLE : View.GONE);
        }
    }

    /** 피드백은 하루 한 번이고 보내면 바로 보정에 반영되므로, 잘못 누른 경우를 막으려고 한 번 더 묻는다 */
    private void confirmFeedback(String feelCode, String feelLabel) {
        if (recommendation == null || noRecommendation() || sending) {
            return;
        }
        Sheet.confirm(this, feedbackConfirmTitle(feelLabel), FEEDBACK_CONFIRM_MESSAGE,
                "다시 고를게요", "보내기", () -> sendFeedback(feelCode)).show();
    }

    static final String FEEDBACK_CONFIRM_MESSAGE =
            "피드백은 하루에 한 번만 보낼 수 있어요. 보내면 다음 추천부터 체감 기온에 반영돼요.";

    static String feedbackConfirmTitle(String feelLabel) {
        return "'" + feelLabel + "'로 보낼까요?";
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
            frame.notice("피드백을 반영했어요 · +" + result.optInt("points_earned", 20) + "P", 0);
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
}
