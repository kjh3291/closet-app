package kr.ac.chungbuk.closet.home;

import android.app.Activity;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import kr.ac.chungbuk.closet.api.ClosetApi;
import kr.ac.chungbuk.closet.ui.Async;
import kr.ac.chungbuk.closet.ui.BottomTabs;
import kr.ac.chungbuk.closet.ui.ErrorText;
import kr.ac.chungbuk.closet.ui.Format;
import kr.ac.chungbuk.closet.ui.Json;
import kr.ac.chungbuk.closet.ui.KoreanTime;
import kr.ac.chungbuk.closet.ui.Palette;
import kr.ac.chungbuk.closet.ui.PendingRequestId;
import kr.ac.chungbuk.closet.ui.ScreenFrame;
import kr.ac.chungbuk.closet.ui.Session;
import kr.ac.chungbuk.closet.ui.Ui;

import org.json.JSONArray;
import org.json.JSONObject;

import java.time.Instant;

/** U9 맞춤 요청: 추위·더위 선택, 안내 문구와 이번 주 남은 횟수, 한 줄 설명, 보내기, 내 요청 목록 (A14, A15). */
public final class RequestActivity extends Activity {
    private static final String[] TYPES = {"COLD_SENSITIVE", "HOT_SENSITIVE"};
    private static final String[] TYPE_LABELS = {"추위를 많이 타요", "더위를 많이 타요"};
    private static final int MAX_MESSAGE = 100;

    private SharedPreferences storage;
    private ClosetApi api;
    private TextView offset;
    private final Button[] typeButtons = new Button[2];
    private TextView guide;
    private TextView quota;
    private EditText input;
    private TextView counter;
    private Button send;
    private TextView status;
    private LinearLayout history;
    private JSONObject requests;
    private String selectedType = TYPES[0];
    private boolean sending;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        storage = Session.storage(this);
        api = Session.api();
        ScreenFrame frame = ScreenFrame.install(this, BottomTabs.Tab.HOME, 150, false);
        LinearLayout hero = Ui.column(this);
        hero.addView(Ui.heroText(this, "맞춤 요청", 22, true));
        offset = Ui.heroText(this, "추위·더위를 많이 타면 체감 기온 보정을 요청할 수 있어요", 13, false);
        hero.addView(Ui.top(this, offset, 6));
        frame.heroContent.addView(hero);

        LinearLayout card = frame.card;
        card.addView(Ui.sectionTitle(this, "어떤 편이에요?"));
        LinearLayout types = Ui.row(this);
        for (int i = 0; i < TYPES.length; i++) {
            String type = TYPES[i];
            Button button = Ui.button(this, TYPE_LABELS[i], Palette.WHITE, Palette.INK, 48);
            button.setOnClickListener(view -> {
                selectedType = type;
                renderType();
            });
            typeButtons[i] = button;
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, Ui.dp(this, 48), 1f);
            if (i > 0) {
                params.setMarginStart(Ui.dp(this, 8));
            }
            types.addView(button, params);
        }
        card.addView(Ui.top(this, types, 10));

        guide = Ui.text(this, "", 13, Palette.INK, false);
        guide.setBackground(Ui.round(Palette.SURFACE, Ui.dp(this, 12)));
        guide.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
        card.addView(Ui.top(this, guide, 12));
        quota = Ui.text(this, "", 13, Palette.RED, true);
        card.addView(Ui.top(this, quota, 8));

        card.addView(Ui.top(this, Ui.text(this, "한 줄 설명 (선택)", 13, Palette.INK, true), 16));
        input = new EditText(this);
        input.setHint("예: 겨울에 손발이 특히 시려요");
        input.setContentDescription("한 줄 설명, 100자 이내");
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(MAX_MESSAGE)});
        input.setSingleLine(true);
        input.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        input.setBackground(Ui.outlined(Palette.WHITE, Palette.LINE, Ui.dp(this, 1), Ui.dp(this, 12)));
        input.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
        input.setTextSize(15);
        card.addView(Ui.top(this, input, 6));
        counter = Ui.text(this, "0 / " + MAX_MESSAGE, 11, Palette.MUTED, false);
        counter.setGravity(Gravity.END);
        card.addView(Ui.top(this, counter, 4));
        input.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }

            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { }

            @Override public void afterTextChanged(Editable s) {
                counter.setText(s.length() + " / " + MAX_MESSAGE);
            }
        });

        status = Ui.text(this, "", 13, Palette.DARK_RED, false);
        Ui.status(status, null);
        card.addView(Ui.top(this, status, 8));
        send = Ui.primary(this, "보내기");
        send.setOnClickListener(view -> sendRequest());
        card.addView(Ui.top(this, send, 10));

        card.addView(Ui.top(this, Ui.sectionTitle(this, "내 요청"), 24));
        history = Ui.column(this);
        card.addView(Ui.top(this, history, 6));
        renderType();
    }

    @Override protected void onResume() {
        super.onResume();
        load();
    }

    private void load() {
        String token = Session.token(this);
        Async.run(this, () -> api.listRequests(token), result -> {
            requests = result;
            render();
        }, error -> {
            if (!Session.restartIfUnauthorized(this, error)) {
                status.setTextColor(Palette.DARK_RED); // a previous success left it green
                Ui.status(status, ErrorText.forError(error));
            }
        });
    }

    private JSONObject quotaFor(String type) {
        JSONArray quotas = Json.array(requests, "quota");
        for (int i = 0; i < quotas.length(); i++) {
            JSONObject item = quotas.optJSONObject(i);
            if (item != null && type.equals(item.optString("request_type"))) {
                return item;
            }
        }
        return null;
    }

    private void render() {
        Double current = Json.num(requests, "request_offset_c");
        if (current != null) {
            offset.setText("지금 맞춤 보정 " + Format.offset(current) + "℃ · 범위 -1.0~+1.0℃");
        }
        renderType();
        history.removeAllViews();
        JSONArray items = Json.array(requests, "items");
        if (items.length() == 0) {
            history.addView(Ui.text(this, "아직 보낸 요청이 없어요.", 13, Palette.MUTED, false));
        }
        for (int i = 0; i < items.length(); i++) {
            JSONObject item = items.optJSONObject(i);
            if (item == null) {
                continue;
            }
            LinearLayout row = Ui.row(this);
            row.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 10));
            LinearLayout texts = Ui.column(this);
            texts.addView(Ui.text(this, typeLabel(item.optString("request_type")), 14, Palette.INK, true));
            Instant created = KoreanTime.parse(Json.str(item, "created_at"));
            String reason = reasonLabel(Json.str(item, "reason_code"));
            texts.addView(Ui.text(this, (created == null ? "" : KoreanTime.dateTime(created))
                    + (reason == null ? "" : " · " + reason), 12, Palette.MUTED, false));
            row.addView(texts, Ui.weighted(1));
            String state = item.optString("status");
            row.addView(Ui.chip(this, statusLabel(state), statusText(state), statusBackground(state)));
            history.addView(row);
            history.addView(Ui.divider(this));
        }
    }

    private void renderType() {
        for (int i = 0; i < TYPES.length; i++) {
            boolean active = TYPES[i].equals(selectedType);
            typeButtons[i].setBackground(Ui.pressable(active
                    ? Ui.outlined(Palette.RED_TINT, Palette.RED, Ui.dp(this, 2), Ui.dp(this, 12))
                    : Ui.outlined(Palette.WHITE, Palette.LINE, Ui.dp(this, 1), Ui.dp(this, 12))));
            typeButtons[i].setTextColor(active ? Palette.RED : Palette.INK);
            typeButtons[i].setSelected(active);
        }
        JSONObject rule = quotaFor(selectedType);
        if (rule == null) {
            guide.setText(requests == null ? "안내 문구를 불러오는 중…" : "이 요청의 안내 문구를 찾지 못했어요.");
            quota.setText("");
            Ui.enable(send, false);
            return;
        }
        String text = Json.str(rule, "guide_text");
        guide.setText(text == null || text.isEmpty() ? "운영자가 정한 기준에 따라 체감 기온 보정을 반영해요." : text);
        boolean enabled = rule.optBoolean("enabled");
        int remaining = rule.optInt("remaining_this_week");
        int limit = rule.optInt("weekly_limit");
        if (!enabled) {
            quota.setText(ErrorText.forCode("REQUEST_DISABLED"));
        } else if (remaining <= 0) {
            quota.setText("이번 주 남은 횟수 0 / " + limit + "회 · 다음 주 월요일에 다시 보낼 수 있어요");
        } else {
            quota.setText("이번 주 남은 횟수 " + remaining + " / " + limit + "회");
        }
        Ui.enable(send, enabled && remaining > 0 && !sending);
    }

    private void sendRequest() {
        if (sending) {
            return;
        }
        String type = selectedType;
        String message = input.getText().toString().trim();
        String token = Session.token(this);
        sending = true;
        Ui.enable(send, false);
        Ui.status(status, null);
        Async.run(this, () -> {
            String requestId = PendingRequestId.idFor(storage, PendingRequestId.CUSTOM_REQUEST, type + "\n" + message);
            JSONObject body = new JSONObject().put("request_id", requestId).put("request_type", type);
            if (!message.isEmpty()) {
                body.put("message", message);
            }
            try {
                JSONObject result = api.createRequest(token, body);
                PendingRequestId.settle(storage, PendingRequestId.CUSTOM_REQUEST, null);
                return result;
            } catch (Exception e) {
                PendingRequestId.settle(storage, PendingRequestId.CUSTOM_REQUEST, e);
                throw e;
            }
        }, result -> {
            sending = false;
            input.setText("");
            Double value = Json.num(result, "request_offset_c");
            String state = result.optString("status");
            status.setTextColor(Palette.OK_TEXT);
            Ui.status(status, "AUTO_APPLIED".equals(state)
                    ? "요청을 반영했어요" + (value == null ? "" : " · 맞춤 보정 " + Format.offset(value) + "℃")
                    : "요청을 보냈어요. 운영자가 확인한 뒤 반영돼요.");
            load();
        }, error -> {
            if (Session.restartIfUnauthorized(this, error)) {
                return;
            }
            sending = false;
            status.setTextColor(Palette.DARK_RED);
            String code = ErrorText.code(error);
            Ui.status(status, ErrorText.keepForRetry(error)
                    ? ErrorText.forError(error) + " 다시 누르면 같은 요청으로 보내요."
                    : ErrorText.forError(error));
            if ("REQUEST_LIMIT_EXCEEDED".equals(code) || "REQUEST_DISABLED".equals(code)) {
                load();
            } else {
                renderType();
            }
        });
    }

    private static String typeLabel(String type) {
        if ("COLD_SENSITIVE".equals(type)) return "추위를 많이 타요";
        if ("HOT_SENSITIVE".equals(type)) return "더위를 많이 타요";
        return type;
    }

    static String statusLabel(String status) {
        switch (status) {
            case "AUTO_APPLIED": return "자동 반영";
            case "PENDING": return "검토 대기";
            case "APPROVED": return "승인";
            case "REJECTED": return "거절";
            default: return status;
        }
    }

    private static int statusText(String status) {
        switch (status) {
            case "AUTO_APPLIED":
            case "APPROVED": return Palette.OK_TEXT;
            case "PENDING": return Palette.WARN_TEXT;
            default: return Palette.DARK_GRAY;
        }
    }

    private static int statusBackground(String status) {
        switch (status) {
            case "AUTO_APPLIED":
            case "APPROVED": return Palette.OK_BG;
            case "PENDING": return Palette.WARN_BG;
            default: return 0xFFEDEBE6;
        }
    }

    static String reasonLabel(String reason) {
        if (reason == null) return null;
        switch (reason) {
            case "REQUEST_LIMIT_EXCEEDED": return "주간 횟수 초과";
            case "REQUEST_DISABLED": return "받지 않는 요청";
            case "OPERATOR_REJECTED": return "운영자 반려";
            default: return null;
        }
    }
}
