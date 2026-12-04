package kr.ac.chungbuk.closet.reward;

import android.app.Activity;
import android.graphics.Typeface;
import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.TextView;

import kr.ac.chungbuk.closet.ui.Async;
import kr.ac.chungbuk.closet.ui.BottomTabs;
import kr.ac.chungbuk.closet.ui.ErrorText;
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

/** U8 쿠폰함: 8자리 코드, 품목 이름, 만료 일시(한국 시간), 사용 가능/만료 (A13). */
public final class CouponsActivity extends Activity {
    private TextView summary;
    private TextView status;
    private LinearLayout list;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ScreenFrame frame = ScreenFrame.install(this, BottomTabs.Tab.POINTS, 150, false);
        LinearLayout hero = Ui.column(this);
        hero.addView(Ui.heroText(this, "쿠폰함", 22, true));
        summary = Ui.heroText(this, "쿠폰을 불러오는 중…", 13, false);
        hero.addView(Ui.top(this, summary, 6));
        frame.heroContent.addView(hero);

        status = Ui.text(this, "", 13, Palette.DARK_RED, false);
        Ui.status(status, null);
        frame.card.addView(status);
        list = Ui.column(this);
        frame.card.addView(Ui.top(this, list, 4));
    }

    @Override protected void onResume() {
        super.onResume();
        String token = Session.token(this);
        Async.run(this, () -> Session.api().listCoupons(token), this::render,
                error -> {
                    if (!Session.restartIfUnauthorized(this, error)) {
                        Ui.status(status, ErrorText.forError(error));
                    }
                });
    }

    /** EXPIRED from the server, or an ISSUED coupon whose expiry already passed before the daily job ran. */
    static boolean isExpired(String status, Instant expiresAt, Instant now) {
        return "EXPIRED".equals(status) || (expiresAt != null && !expiresAt.isAfter(now));
    }

    private void render(JSONObject result) {
        Ui.status(status, null);
        JSONArray coupons = Json.array(result, "coupons");
        Instant now = Instant.now();
        List<JSONObject> items = new ArrayList<>();
        for (int i = 0; i < coupons.length(); i++) {
            JSONObject coupon = coupons.optJSONObject(i);
            if (coupon != null) {
                items.add(coupon);
            }
        }
        items.sort(Comparator.comparing((JSONObject coupon) -> isExpired(coupon.optString("status"),
                KoreanTime.parse(Json.str(coupon, "expires_at")), now))
                .thenComparing(coupon -> Json.str(coupon, "expires_at") == null ? "" : Json.str(coupon, "expires_at")));
        int usable = 0;
        list.removeAllViews();
        for (JSONObject coupon : items) {
            Instant expires = KoreanTime.parse(Json.str(coupon, "expires_at"));
            boolean expired = isExpired(coupon.optString("status"), expires, now);
            if (!expired) {
                usable++;
            }
            list.addView(couponCard(coupon, expires, expired));
        }
        if (items.isEmpty()) {
            list.addView(Ui.text(this, "아직 받은 쿠폰이 없어요. 포인트 화면에서 교환해 보세요.", 14, Palette.MUTED, false));
        }
        summary.setText("사용 가능 " + usable + "장 · 전체 " + items.size() + "장");
    }

    private LinearLayout couponCard(JSONObject coupon, Instant expires, boolean expired) {
        LinearLayout card = Ui.column(this);
        card.setBackground(Ui.outlined(expired ? Palette.SURFACE : Palette.WHITE,
                expired ? Palette.LINE : Palette.RED, Ui.dp(this, expired ? 1 : 2), Ui.dp(this, 14)));
        card.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 14));
        LinearLayout top = Ui.row(this);
        top.addView(Ui.text(this, coupon.optString("reward_name"), 15, expired ? Palette.MUTED : Palette.INK, true),
                Ui.weighted(1));
        top.addView(expired ? Ui.chip(this, "만료", Palette.DARK_GRAY, 0xFFEDEBE6)
                : Ui.chip(this, "사용 가능", Palette.OK_TEXT, Palette.OK_BG));
        card.addView(top);
        String code = coupon.optString("code");
        TextView codeView = Ui.text(this, spaced(code), 26, expired ? Palette.MUTED : Palette.INK, true);
        codeView.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        codeView.setLetterSpacing(0.08f);
        codeView.setTextIsSelectable(!expired);
        codeView.setContentDescription("쿠폰 코드 " + code.replace("", " ").trim());
        card.addView(Ui.top(this, codeView, 8));
        card.addView(Ui.top(this, Ui.text(this, expires == null ? "만료 일시 미정"
                : KoreanTime.full(expires) + (expired ? " 만료" : "까지 사용"), 12, Palette.MUTED, false), 4));
        LinearLayout wrapper = Ui.column(this);
        wrapper.setPadding(0, 0, 0, Ui.dp(this, 10));
        wrapper.addView(card);
        return wrapper;
    }

    /** "7KQ2M9XA" → "7KQ2 M9XA" */
    static String spaced(String code) {
        return code.length() == 8 ? code.substring(0, 4) + " " + code.substring(4) : code;
    }
}
