package kr.ac.chungbuk.closet.reward;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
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
import kr.ac.chungbuk.closet.ui.ScreenCache;
import kr.ac.chungbuk.closet.ui.ScreenFrame;
import kr.ac.chungbuk.closet.ui.Session;
import kr.ac.chungbuk.closet.ui.Sheet;
import kr.ac.chungbuk.closet.ui.Ticket;
import kr.ac.chungbuk.closet.ui.Ui;

import org.json.JSONArray;
import org.json.JSONObject;

import java.time.Instant;

/** U7 포인트·교환: 잔액, 오늘 수집 적립, 쿠폰 교환, 적립·차감 내역, 쿠폰함 진입 (A3, A10, A11, A12). */
public final class PointsActivity extends Activity {
    private static final int HISTORY_LIMIT = 50;
    /** Width of the ticket stub that holds the exchange button. */
    private static final int STUB_DP = 100;

    private SharedPreferences storage;
    private ClosetApi api;
    private ScreenFrame frame;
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
        frame = ScreenFrame.install(this, BottomTabs.Tab.POINTS, 184, false);
        LinearLayout hero = Ui.column(this);
        LinearLayout top = Ui.row(this);
        top.addView(Ui.heroTitle(this, "포인트"), Ui.weighted(1));
        TextView coupons = Ui.heroPill(this, "쿠폰함 ›", Icons.Type.TICKET);
        coupons.setOnClickListener(view -> startActivity(new Intent(this, CouponsActivity.class)));
        top.addView(coupons);
        hero.addView(top);
        hero.addView(Ui.top(this, Ui.heroSub(this, "내 포인트"), 10));
        balance = Ui.reading(this, "—", 52, Palette.WHITE);
        hero.addView(Ui.top(this, balance, 2));
        frame.heroContent.addView(hero);

        LinearLayout card = frame.card;
        status = Ui.statusView(this);
        card.addView(status);
        ((LinearLayout.LayoutParams) status.getLayoutParams()).bottomMargin = Ui.dp(this, 12);
        LinearLayout todayRow = Ui.row(this);
        todayRow.addView(Ui.text(this, "오늘 수집 적립", 15, Palette.INK, true), Ui.weighted(1));
        today = Ui.reading(this, "", 17, Palette.INK);
        todayRow.addView(today);
        card.addView(todayRow);
        todayBar = new ProgressLine(this);
        card.addView(todayBar, Ui.lp(Ui.MATCH, Ui.dp(this, 10)));
        Ui.top(this, todayBar, 10);
        capNote = Ui.caption(this, capNote(300));
        card.addView(Ui.top(this, capNote, 8));

        card.addView(Ui.top(this, Ui.sectionTitle(this, "쿠폰 교환"), 32));
        rewards = Ui.column(this);
        card.addView(Ui.top(this, rewards, 12));
        card.addView(Ui.top(this, Ui.sectionTitle(this, "포인트 내역"), 24));
        history = Ui.column(this);
        card.addView(Ui.top(this, history, 4));

        // Back on this tab: show the last balance and list at once, the refresh in onResume follows.
        JSONObject[] last = ScreenCache.get(this, ScreenCache.POINTS, JSONObject[].class);
        if (last != null) {
            render(last[0], last[1], last[2]);
        } else {
            frame.showLoading();
        }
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
            ScreenCache.put(this, ScreenCache.POINTS, result);
            frame.hideLoading();
            Ui.status(status, notice);
            render(result[0], result[1], result[2]);
        }, error -> {
            if (!Session.restartIfUnauthorized(this, error)) {
                frame.hideLoading();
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
        todayBar.setSegments(cap > 0 && cap % 100 == 0 ? Math.min(10, cap / 100) : 1);
        todayBar.setFraction(cap <= 0 ? 0 : earned / (float) cap);
        capNote.setText(capNote(cap));

        rewards.removeAllViews();
        JSONArray items = Json.array(catalog, "rewards");
        if (items.length() == 0) {
            rewards.addView(Ui.empty(this, Icons.Type.TICKET, "지금 교환할 수 있는 쿠폰이 없어요."));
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
            history.addView(Ui.top(this, Ui.empty(this, Icons.Type.LIST, "아직 포인트 내역이 없어요."), 8));
        }
        for (int i = 0; i < entries.length(); i++) {
            JSONObject entry = entries.optJSONObject(i);
            if (entry == null) {
                continue;
            }
            int amount = entry.optInt("amount");
            LinearLayout row = Ui.row(this);
            row.setMinimumHeight(Ui.dp(this, 64));
            row.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 10));
            row.addView(amount < 0
                    ? Ui.iconBadge(this, Icons.Type.MINUS, Palette.INK, Palette.SURFACE, 36)
                    : Ui.iconBadge(this, Icons.Type.PLUS, Palette.RED, Palette.RED_TINT, 36));
            LinearLayout texts = Ui.column(this);
            texts.setPadding(Ui.dp(this, 12), 0, Ui.dp(this, 8), 0);
            String description = Json.str(entry, "description");
            texts.addView(Ui.text(this, description == null ? reasonLabel(entry.optString("reason")) : description,
                    15, Palette.INK, false));
            Instant created = KoreanTime.parse(Json.str(entry, "created_at"));
            texts.addView(Ui.caption(this, reasonLabel(entry.optString("reason"))
                    + (created == null ? "" : " · " + KoreanTime.dateTime(created))));
            row.addView(texts, Ui.weighted(1));
            row.addView(Ui.reading(this, Format.signedPoints(amount), 18, amount < 0 ? Palette.INK : Palette.RED));
            history.addView(row);
            if (i < entries.length() - 1) {
                history.addView(Ui.insetDivider(this, 48));
            }
        }
    }

    private LinearLayout rewardRow(JSONObject reward) {
        int cost = reward.optInt("cost");
        int stock = reward.optInt("stock");
        String name = reward.optString("name");
        LinearLayout row = Ui.row(this);
        row.setMinimumHeight(Ui.dp(this, 88));
        // Meal-ticket shape: details on the left, the exchange button on a torn-off stub on the right.
        row.setBackground(new Ticket(this, Palette.WHITE, Palette.LINE, Ticket.Tear.END, STUB_DP));
        row.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), 0, Ui.dp(this, 14));
        LinearLayout texts = Ui.column(this);
        texts.setPadding(0, 0, Ui.dp(this, 12), 0);
        texts.addView(Ui.text(this, name, 16, Palette.INK, true));
        LinearLayout price = Ui.row(this);
        price.addView(Ui.reading(this, Format.points(cost), 17, Palette.RED));
        TextView meta = Ui.caption(this, (stock > 0 ? "남은 수량 " + stock + "개" : "품절")
                + " · 발급 후 " + reward.optInt("valid_days") + "일 사용");
        meta.setPadding(Ui.dp(this, 8), 0, 0, 0);
        price.addView(meta, Ui.weighted(1));
        texts.addView(Ui.top(this, price, 4));
        row.addView(texts, Ui.weighted(1));
        boolean enough = currentBalance >= cost;
        // "n P 부족" on two lines, so a larger system font size does not cut it to "1,000P…".
        Button exchange = Ui.button(this, stock <= 0 ? "품절" : enough ? "교환" : Format.points(cost - currentBalance)
                + "\n부족", Palette.RED, Palette.WHITE, 44);
        exchange.setTextSize(stock > 0 && enough ? 15 : 12);
        exchange.setSingleLine(false);
        exchange.setMaxLines(2);
        exchange.setLineSpacing(0, 1f);
        exchange.setMinHeight(Ui.dp(this, 48));
        exchange.setPadding(Ui.dp(this, 4), Ui.dp(this, 6), Ui.dp(this, 4), Ui.dp(this, 6));
        if (stock <= 0 || !enough) {
            exchange.setBackground(Ui.pressable(Ui.round(Palette.SURFACE_STRONG, Ui.dp(this, 12))));
            exchange.setTextColor(Palette.MUTED);
        } else {
            exchange.setBackground(Ui.pressable(Ui.round(Palette.RED, Ui.dp(this, 12)), 0x40FFFFFF));
        }
        Ui.enable(exchange, stock > 0 && enough && !redeeming);
        if (stock <= 0 || !enough) {
            exchange.setAlpha(1f); // the gray fill and text already say it cannot be pressed
        }
        exchange.setOnClickListener(view -> confirm(reward));
        LinearLayout stub = Ui.row(this);
        stub.setGravity(Gravity.CENTER);
        stub.addView(exchange, new LinearLayout.LayoutParams(Ui.dp(this, STUB_DP - 20), Ui.WRAP));
        row.addView(stub, new LinearLayout.LayoutParams(Ui.dp(this, STUB_DP), Ui.MATCH));
        LinearLayout wrapper = Ui.column(this);
        wrapper.addView(row);
        wrapper.setPadding(0, 0, 0, Ui.dp(this, 10));
        return wrapper;
    }

    private void confirm(JSONObject reward) {
        int cost = reward.optInt("cost");
        Sheet sheet = Sheet.confirm(this, reward.optString("name"),
                Format.points(cost) + "를 써서 쿠폰으로 교환할까요?\n교환 후 "
                        + reward.optInt("valid_days") + "일 안에 사용해야 해요.",
                "취소", "교환하기", () -> redeem(reward.optInt("id")));
        LinearLayout after = Ui.row(this);
        after.setBackground(Ui.round(Palette.SURFACE, Ui.dp(this, 14)));
        after.setPadding(Ui.dp(this, 16), Ui.dp(this, 12), Ui.dp(this, 16), Ui.dp(this, 12));
        after.addView(Ui.text(this, "교환 후 남는 포인트", 14, Palette.MUTED, false), Ui.weighted(1));
        after.addView(Ui.reading(this, Format.points(Math.max(0, currentBalance - cost)), 18, Palette.INK));
        sheet.panel.addView(Ui.top(this, after, 16), sheet.panel.getChildCount() - 1);
        sheet.show();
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
            showCoupon(coupon, expires);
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

    /** After an exchange: the new coupon as a ticket, with its code, expiry and the balance left. */
    private void showCoupon(JSONObject coupon, Instant expires) {
        Sheet sheet = Sheet.create(this, "쿠폰을 받았어요", null);
        LinearLayout ticket = Ui.column(this);
        ticket.setBackground(new Ticket(this, Palette.RED_TINT, Palette.RED_LINE, Ticket.Tear.TOP, 52));
        ticket.setPadding(Ui.dp(this, 20), 0, Ui.dp(this, 20), Ui.dp(this, 18));
        TextView name = Ui.text(this, coupon.optString("reward_name"), 16, Palette.INK, true);
        name.setGravity(Gravity.CENTER_VERTICAL);
        ticket.addView(name, Ui.lp(Ui.MATCH, Ui.dp(this, 52)));
        String code = coupon.optString("code");
        TextView codeView = Ui.text(this, CouponsActivity.spaced(code), 30, Palette.INK, true);
        codeView.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        codeView.setLetterSpacing(0.08f);
        codeView.setTextIsSelectable(true);
        codeView.setContentDescription("쿠폰 코드 " + code.replace("", " ").trim());
        ticket.addView(Ui.top(this, codeView, 14));
        if (expires != null) {
            ticket.addView(Ui.top(this, Ui.caption(this, KoreanTime.full(expires) + "까지"), 4));
        }
        sheet.panel.addView(Ui.top(this, ticket, 16));
        LinearLayout left = Ui.row(this);
        left.setPadding(Ui.dp(this, 4), 0, Ui.dp(this, 4), 0);
        left.addView(Ui.text(this, "남은 포인트", 14, Palette.MUTED, false), Ui.weighted(1));
        left.addView(Ui.reading(this, Format.points(coupon.optInt("balance")), 18, Palette.INK));
        sheet.panel.addView(Ui.top(this, left, 14));
        sheet.actions("닫기", null, "쿠폰함 보기", () -> startActivity(new Intent(this, CouponsActivity.class)));
        sheet.show();
    }

    static String capNote(int dailyCap) {
        return "같은 센서는 1시간에 한 번, 하루 최대 " + Format.points(dailyCap) + "까지 받을 수 있어요.";
    }

    private static String reasonLabel(String reason) {
        switch (reason) {
            case "COLLECT": return "수집 적립";
            case "FEEDBACK": return "피드백 적립";
            case "REDEEM": return "쿠폰 교환";
            case "ADMIN": return "운영자 지급";
            default: return reason;
        }
    }
}
