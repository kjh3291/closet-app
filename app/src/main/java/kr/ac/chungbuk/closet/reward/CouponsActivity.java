package kr.ac.chungbuk.closet.reward;

import android.app.Activity;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

import kr.ac.chungbuk.closet.ui.Async;
import kr.ac.chungbuk.closet.ui.BottomTabs;
import kr.ac.chungbuk.closet.ui.ErrorText;
import kr.ac.chungbuk.closet.ui.Icons;
import kr.ac.chungbuk.closet.ui.Json;
import kr.ac.chungbuk.closet.ui.KoreanTime;
import kr.ac.chungbuk.closet.ui.Palette;
import kr.ac.chungbuk.closet.ui.ScreenFrame;
import kr.ac.chungbuk.closet.ui.Session;
import kr.ac.chungbuk.closet.ui.Ticket;
import kr.ac.chungbuk.closet.ui.Ui;

import org.json.JSONArray;
import org.json.JSONObject;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** U8 쿠폰함: 8자리 코드, 품목 이름, 만료 일시(한국 시간), 사용 가능/만료 (A13). */
public final class CouponsActivity extends Activity {
    /** Height of the ticket's header (name and state) above the tear line. */
    private static final int HEADER_DP = 52;

    private TextView summary;
    private TextView status;
    private LinearLayout list;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ScreenFrame frame = ScreenFrame.install(this, BottomTabs.Tab.POINTS, 150, false);
        LinearLayout hero = Ui.column(this);
        hero.addView(Ui.heroTitle(this, "쿠폰함"));
        summary = Ui.heroSub(this, "쿠폰을 불러오는 중…");
        hero.addView(Ui.top(this, summary, 6));
        frame.heroContent.addView(hero);

        status = Ui.statusView(this);
        frame.card.addView(status);
        list = Ui.column(this);
        frame.card.addView(Ui.top(this, list, 0));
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
            list.addView(Ui.empty(this, Icons.Type.TICKET, "아직 받은 쿠폰이 없어요. 포인트 화면에서 교환해 보세요."));
        }
        summary.setText("사용 가능 " + usable + "장 · 전체 " + items.size() + "장");
    }

    private LinearLayout couponCard(JSONObject coupon, Instant expires, boolean expired) {
        LinearLayout card = Ui.column(this);
        card.setBackground(new Ticket(this, expired ? Palette.SURFACE : Palette.WHITE,
                expired ? Palette.LINE : Palette.RED, Ticket.Tear.TOP, HEADER_DP));
        card.setPadding(Ui.dp(this, 20), 0, Ui.dp(this, 20), Ui.dp(this, 18));
        LinearLayout top = Ui.row(this);
        top.addView(Ui.text(this, coupon.optString("reward_name"), 16, expired ? Palette.MUTED : Palette.INK, true),
                Ui.weighted(1));
        top.addView(expired ? Ui.chip(this, "만료", Palette.DARK_GRAY, Palette.SURFACE_STRONG)
                : Ui.chip(this, "사용 가능", Ui.Tone.OK));
        card.addView(top, Ui.lp(Ui.MATCH, Ui.dp(this, HEADER_DP)));
        String code = coupon.optString("code");
        TextView codeView = Ui.text(this, spaced(code), 30, expired ? Palette.MUTED : Palette.INK, true);
        codeView.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        codeView.setLetterSpacing(0.08f);
        codeView.setTextIsSelectable(!expired);
        codeView.setContentDescription("쿠폰 코드 " + code.replace("", " ").trim());
        card.addView(Ui.top(this, codeView, 14));
        TextView until = Ui.caption(this, expires == null ? "만료 일시 미정"
                : KoreanTime.full(expires) + (expired ? " 만료" : "까지 사용"));
        until.setGravity(Gravity.CENTER_VERTICAL);
        card.addView(Ui.top(this, until, 4));
        LinearLayout wrapper = Ui.column(this);
        wrapper.setPadding(0, 0, 0, Ui.dp(this, 12));
        wrapper.addView(card);
        return wrapper;
    }

    /** "7KQ2M9XA" → "7KQ2 M9XA" */
    static String spaced(String code) {
        return code.length() == 8 ? code.substring(0, 4) + " " + code.substring(4) : code;
    }
}
