package kr.ac.chungbuk.closet.reward;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import kr.ac.chungbuk.closet.api.ClosetApi;
import kr.ac.chungbuk.closet.ui.Async;
import kr.ac.chungbuk.closet.ui.BottomTabs;
import kr.ac.chungbuk.closet.ui.ErrorText;
import kr.ac.chungbuk.closet.ui.Format;
import kr.ac.chungbuk.closet.ui.Icons;
import kr.ac.chungbuk.closet.ui.Json;
import kr.ac.chungbuk.closet.ui.KoreanTime;
import kr.ac.chungbuk.closet.ui.Palette;
import kr.ac.chungbuk.closet.ui.PendingRequestId;
import kr.ac.chungbuk.closet.ui.ProgressLine;
import kr.ac.chungbuk.closet.ui.ScreenFrame;
import kr.ac.chungbuk.closet.ui.Session;
import kr.ac.chungbuk.closet.ui.Ui;

import org.json.JSONArray;
import org.json.JSONObject;

import java.time.Instant;

/** U7 포인트·교환: 잔액, 오늘 수집 적립, 쿠폰 교환, 적립·차감 내역, 쿠폰함 진입 (A3, A10, A11, A12). */
public final class PointsActivity extends Activity {
    private static final int HISTORY_LIMIT = 50;

    private SharedPreferences storage;
    private ClosetApi api;
    private TextView balance;
    private TextView today;
    private TextView capNote;
    private ProgressLine todayBar;
    private TextView status;
    private LinearLayout rewards;
    private LinearLayout history;
    private int currentBalance;
    private boolean redeeming;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        storage = Session.storage(this);
        api = Session.api();
        ScreenFrame frame = ScreenFrame.install(this, BottomTabs.Tab.POINTS, 170, false);
        LinearLayout hero = Ui.column(this);
        LinearLayout top = Ui.row(this);
        top.addView(Ui.heroText(this, "포인트", 22, true), Ui.weighted(1));
        TextView coupons = Ui.heroText(this, "쿠폰함 ›", 13, true);
        coupons.setShadowLayer(0, 0, 0, 0);
        coupons.setCompoundDrawablesRelative(Icons.of(this, Icons.Type.TICKET, Palette.WHITE, 16), null, null, null);
        coupons.setCompoundDrawablePadding(Ui.dp(this, 6));
        coupons.setGravity(Gravity.CENTER_VERTICAL);
        coupons.setBackground(Ui.pressable(Ui.round(0x33FFFFFF, Ui.dp(this, 999))));
        coupons.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8));
        coupons.setOnClickListener(view -> startActivity(new Intent(this, CouponsActivity.class)));
        top.addView(coupons);
        hero.addView(top);
        hero.addView(Ui.top(this, Ui.heroText(this, "내 포인트", 13, false), 12));
        balance = Ui.heroText(this, "—", 40, false);
        balance.setTypeface(Ui.black());
        hero.addView(balance);
        frame.heroContent.addView(hero);

        LinearLayout card = frame.card;
        status = Ui.text(this, "", 13, Palette.DARK_RED, false);
        Ui.status(status, null);
        card.addView(status);
        LinearLayout todayRow = Ui.row(this);
        todayRow.addView(Ui.text(this, "오늘 수집 적립", 14, Palette.INK, true), Ui.weighted(1));
        today = Ui.text(this, "", 13, Palette.MUTED, false);
        todayRow.addView(today);
        card.addView(Ui.top(this, todayRow, 4));
        todayBar = new ProgressLine(this);
        card.addView(todayBar, Ui.lp(Ui.MATCH, Ui.dp(this, 8)));
        Ui.top(this, todayBar, 8);
        capNote = Ui.text(this, capNote(300), 12, Palette.MUTED, false);
        card.addView(Ui.top(this, capNote, 6));

        card.addView(Ui.top(this, Ui.sectionTitle(this, "쿠폰 교환"), 24));
        rewards = Ui.column(this);
        card.addView(Ui.top(this, rewards, 6));
        card.addView(Ui.top(this, Ui.sectionTitle(this, "포인트 내역"), 24));
        history = Ui.column(this);
        card.addView(Ui.top(this, history, 6));
    }

    @Override protected void onResume() {
        super.onResume();
        load(null);
    }

    /** @param notice message to show after the refresh, or null to clear it */
    private void load(String notice) {
        String token = Session.token(this);
        Async.run(this, () -> new JSONObject[]{
                api.getProfile(token), api.listPoints(token, HISTORY_LIMIT), api.listRewards(token)
        }, result -> {
            Ui.status(status, notice);
            render(result[0], result[1], result[2]);
        }, error -> {
            if (!Session.restartIfUnauthorized(this, error)) {
                Ui.status(status, ErrorText.forError(error));
            }
        });
    }

    private void render(JSONObject me, JSONObject points, JSONObject catalog) {
        currentBalance = points.has("balance") ? points.optInt("balance") : me.optInt("balance");
        balance.setText(Format.points(currentBalance));
        int earned = me.optInt("today_collect_points");
        int cap = me.optInt("daily_cap", 300);
        today.setText(earned + " / " + Format.points(cap));
        todayBar.setFraction(cap <= 0 ? 0 : earned / (float) cap);
        capNote.setText(capNote(cap));

        rewards.removeAllViews();
        JSONArray items = Json.array(catalog, "rewards");
        if (items.length() == 0) {
            rewards.addView(Ui.text(this, "지금 교환할 수 있는 쿠폰이 없어요.", 13, Palette.MUTED, false));
        }
        for (int i = 0; i < items.length(); i++) {
            JSONObject reward = items.optJSONObject(i);
            if (reward != null) {
                rewards.addView(rewardRow(reward));
            }
        }

        history.removeAllViews();
        JSONArray entries = Json.array(points, "history");
        if (entries.length() == 0) {
            history.addView(Ui.text(this, "아직 포인트 내역이 없어요.", 13, Palette.MUTED, false));
        }
        for (int i = 0; i < entries.length(); i++) {
            JSONObject entry = entries.optJSONObject(i);
            if (entry == null) {
                continue;
            }
            LinearLayout row = Ui.row(this);
            row.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 10));
            LinearLayout texts = Ui.column(this);
            String description = Json.str(entry, "description");
            texts.addView(Ui.text(this, description == null ? reasonLabel(entry.optString("reason")) : description,
                    14, Palette.INK, false));
            Instant created = KoreanTime.parse(Json.str(entry, "created_at"));
            texts.addView(Ui.text(this, reasonLabel(entry.optString("reason"))
                    + (created == null ? "" : " · " + KoreanTime.dateTime(created)), 12, Palette.MUTED, false));
            row.addView(texts, Ui.weighted(1));
            int amount = entry.optInt("amount");
            row.addView(Ui.text(this, Format.signedPoints(amount), 15, amount < 0 ? Palette.INK : Palette.RED, true));
            history.addView(row);
            history.addView(Ui.divider(this));
        }
    }

    private LinearLayout rewardRow(JSONObject reward) {
        int cost = reward.optInt("cost");
        int stock = reward.optInt("stock");
        String name = reward.optString("name");
        LinearLayout row = Ui.row(this);
        row.setBackground(Ui.outlined(Palette.WHITE, Palette.LINE, Ui.dp(this, 1), Ui.dp(this, 14)));
        row.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12));
        LinearLayout texts = Ui.column(this);
        texts.addView(Ui.text(this, name, 15, Palette.INK, true));
        texts.addView(Ui.text(this, Format.points(cost) + " · " + (stock > 0 ? "남은 수량 " + stock + "개" : "품절")
                + " · 발급 후 " + reward.optInt("valid_days") + "일 사용", 12, Palette.MUTED, false));
        row.addView(texts, Ui.weighted(1));
        boolean enough = currentBalance >= cost;
        Button exchange = Ui.button(this, stock <= 0 ? "품절" : enough ? "교환" : Format.points(cost - currentBalance)
                + " 부족", Palette.RED, Palette.WHITE, 38);
        exchange.setTextSize(13);
        Ui.enable(exchange, stock > 0 && enough && !redeeming);
        exchange.setOnClickListener(view -> confirm(reward));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(Ui.WRAP, Ui.dp(this, 38));
        params.setMarginStart(Ui.dp(this, 8));
        row.addView(exchange, params);
        LinearLayout wrapper = Ui.column(this);
        wrapper.addView(row);
        wrapper.setPadding(0, 0, 0, Ui.dp(this, 8));
        return wrapper;
    }

    private void confirm(JSONObject reward) {
        new AlertDialog.Builder(this)
                .setTitle(reward.optString("name"))
                .setMessage(Format.points(reward.optInt("cost")) + "를 써서 쿠폰으로 교환할까요?\n교환 후 "
                        + reward.optInt("valid_days") + "일 안에 사용해야 해요.")
                .setNegativeButton("취소", null)
                .setPositiveButton("교환하기", (dialog, which) -> redeem(reward.optInt("id")))
                .show();
    }

    private void redeem(int rewardId) {
        if (redeeming) {
            return;
        }
        redeeming = true;
        String token = Session.token(this);
        Async.run(this, () -> {
            String requestId = PendingRequestId.idFor(storage, PendingRequestId.REDEMPTION, "reward:" + rewardId);
            try {
                JSONObject coupon = api.createRedemption(token,
                        new JSONObject().put("request_id", requestId).put("reward_id", rewardId));
                PendingRequestId.settle(storage, PendingRequestId.REDEMPTION, null);
                return coupon;
            } catch (Exception e) {
                PendingRequestId.settle(storage, PendingRequestId.REDEMPTION, e);
                throw e;
            }
        }, coupon -> {
            redeeming = false;
            Instant expires = KoreanTime.parse(Json.str(coupon, "expires_at"));
            new AlertDialog.Builder(this)
                    .setTitle("쿠폰을 받았어요")
                    .setMessage(coupon.optString("reward_name") + "\n코드 " + coupon.optString("code")
                            + (expires == null ? "" : "\n" + KoreanTime.full(expires) + "까지")
                            + "\n남은 포인트 " + Format.points(coupon.optInt("balance")))
                    .setPositiveButton("쿠폰함 보기", (dialog, which) ->
                            startActivity(new Intent(this, CouponsActivity.class)))
                    .setNegativeButton("닫기", null)
                    .show();
            load(null);
        }, error -> {
            if (Session.restartIfUnauthorized(this, error)) {
                return;
            }
            redeeming = false;
            if (ErrorText.keepForRetry(error)) {
                Ui.status(status, ErrorText.forError(error) + " 다시 누르면 같은 교환 요청으로 보내요.");
            } else {
                load(ErrorText.forError(error)); // balance or stock changed: refresh but keep the reason
            }
        });
    }

    static String capNote(int dailyCap) {
        return "같은 센서는 1시간에 한 번, 하루 최대 " + Format.points(dailyCap) + "까지 받을 수 있어요.";
    }

    private static String reasonLabel(String reason) {
        switch (reason) {
            case "COLLECT": return "수집 적립";
            case "FEEDBACK": return "피드백 적립";
            case "REDEEM": return "쿠폰 교환";
            default: return reason;
        }
    }
}
