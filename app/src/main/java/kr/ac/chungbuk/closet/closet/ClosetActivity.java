package kr.ac.chungbuk.closet.closet;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import kr.ac.chungbuk.closet.api.ClosetApi;
import kr.ac.chungbuk.closet.ui.AssetImages;
import kr.ac.chungbuk.closet.ui.Async;
import kr.ac.chungbuk.closet.ui.AvatarView;
import kr.ac.chungbuk.closet.ui.BottomTabs;
import kr.ac.chungbuk.closet.ui.ErrorText;
import kr.ac.chungbuk.closet.ui.HeroBackground;
import kr.ac.chungbuk.closet.ui.Icons;
import kr.ac.chungbuk.closet.ui.Json;
import kr.ac.chungbuk.closet.ui.Palette;
import kr.ac.chungbuk.closet.ui.ProgressLine;
import kr.ac.chungbuk.closet.ui.ScreenCache;
import kr.ac.chungbuk.closet.ui.ScreenFrame;
import kr.ac.chungbuk.closet.ui.Session;
import kr.ac.chungbuk.closet.ui.Ui;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** U6 옷장: 아바타 착용 미리보기, 다음 보상 진행, 부위별 의복, 착용 저장 (A8, A9). */
public final class ClosetActivity extends Activity {
    private static final int COLUMNS = 3;

    private ClosetApi api;
    private ScreenFrame frame;
    private AvatarView avatar;
    /** Shown in the avatar's place until the outfit arrives, so the avatar never appears without clothes. */
    private View avatarLoading;
    private LinearLayout chips;
    private TextView milestoneTitle;
    private TextView milestoneCount;
    private ProgressLine milestoneBar;
    private final Button[] slotTabs = new Button[Clothes.SLOTS.length];
    private LinearLayout grid;
    private TextView status;
    /** Pops up from the bottom only while the outfit differs from the saved one. */
    private LinearLayout saveBar;
    private Button save;
    private Button revert;
    private boolean barShown;

    /** item_id → name for owned items (server names win over the catalog). */
    private final Map<String, String> owned = new LinkedHashMap<>();
    private final Map<String, String> ownedSlot = new HashMap<>();
    private final Map<String, String> saved = new HashMap<>();
    private final Map<String, String> draft = new HashMap<>();
    private String slot = Clothes.OUTER;
    private boolean loaded;
    private boolean saving;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        api = Session.api();
        frame = ScreenFrame.install(this, BottomTabs.Tab.CLOSET, 330, true);
        buildHero(frame.heroContent);
        buildCard(frame.card);
        renderAll();
        // Back on this tab: show the last outfit at once, the refresh in onResume follows.
        JSONObject last = ScreenCache.get(this, ScreenCache.CLOSET, JSONObject.class);
        if (last != null) {
            apply(last);
        } else {
            avatar.setVisibility(View.INVISIBLE);
            chips.setVisibility(View.INVISIBLE);
            avatarLoading.setVisibility(View.VISIBLE);
            frame.showLoading();
        }
    }

    @Override protected void onResume() {
        super.onResume();
        frame.refreshBackground();
        if (!saving) {
            load();
        }
    }

    private void buildHero(FrameLayout hero) {
        LinearLayout column = Ui.column(this);
        column.setGravity(Gravity.CENTER_HORIZONTAL);
        hero.addView(column, new FrameLayout.LayoutParams(Ui.MATCH, Ui.MATCH));
        LinearLayout top = Ui.row(this);
        TextView title = Ui.heroTitle(this, "옷장");
        title.setShadowLayer(Ui.dp(this, 6), 0, Ui.dp(this, 1), 0x59000000);
        top.addView(title, Ui.weighted(1));
        TextView background = Ui.heroPill(this, "배경 바꾸기", Icons.Type.IMAGE);
        background.setOnClickListener(view -> HeroBackground.choose(this, frame::refreshBackground));
        top.addView(background);
        column.addView(top, Ui.lp(Ui.MATCH, Ui.WRAP));

        FrameLayout avatarBox = new FrameLayout(this);
        avatar = new AvatarView(this);
        avatarBox.addView(avatar, new FrameLayout.LayoutParams(Ui.MATCH, Ui.MATCH));
        avatarLoading = Ui.spinner(this, Palette.WHITE);
        avatarLoading.setVisibility(View.GONE);
        avatarBox.addView(avatarLoading, new FrameLayout.LayoutParams(
                Ui.dp(this, 36), Ui.dp(this, 36), Gravity.CENTER));
        LinearLayout.LayoutParams avatarParams = new LinearLayout.LayoutParams(Ui.dp(this, 160), 0, 1f);
        avatarParams.topMargin = Ui.dp(this, 2);
        column.addView(avatarBox, avatarParams);
        chips = Ui.row(this);
        chips.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams chipParams = Ui.lp(Ui.MATCH, Ui.WRAP);
        chipParams.topMargin = Ui.dp(this, 8);
        column.addView(chips, chipParams);
    }

    private void buildCard(LinearLayout card) {
        LinearLayout milestone = Ui.row(this);
        milestone.setBackground(Ui.round(Palette.SURFACE, Ui.dp(this, Ui.R_BLOCK)));
        milestone.setPadding(Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 16), Ui.dp(this, 14));
        milestone.addView(Ui.iconBadge(this, Icons.Type.GIFT, Palette.RED, Palette.WHITE, 40));
        LinearLayout texts = Ui.column(this);
        texts.setPadding(Ui.dp(this, 12), 0, 0, 0);
        LinearLayout line = Ui.row(this);
        milestoneTitle = Ui.text(this, "다음 보상을 불러오는 중…", 15, Palette.INK, true);
        line.addView(milestoneTitle, Ui.weighted(1));
        milestoneCount = Ui.reading(this, "", 16, Palette.MUTED);
        line.addView(milestoneCount);
        texts.addView(line);
        milestoneBar = new ProgressLine(this);
        LinearLayout.LayoutParams barParams = Ui.lp(Ui.MATCH, Ui.dp(this, 8));
        barParams.topMargin = Ui.dp(this, 10);
        texts.addView(milestoneBar, barParams);
        milestone.addView(texts, Ui.weighted(1));
        card.addView(milestone);

        LinearLayout tabs = Ui.segmentTrack(this);
        for (int i = 0; i < Clothes.SLOTS.length; i++) {
            String value = Clothes.SLOTS[i];
            Button tab = Ui.segment(this, Clothes.slotLabel(value));
            tab.setOnClickListener(view -> {
                slot = value;
                renderAll();
            });
            slotTabs[i] = tab;
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, Ui.dp(this, 48), 1f);
            if (i > 0) {
                params.setMarginStart(Ui.dp(this, 4));
            }
            tabs.addView(tab, params);
        }
        card.addView(Ui.top(this, tabs, 20));
        grid = Ui.column(this);
        card.addView(Ui.top(this, grid, 12));
        status = Ui.statusView(this);
        card.addView(Ui.top(this, status, 12));
        buildSaveBar();
    }

    private void buildSaveBar() {
        saveBar = Ui.row(this);
        saveBar.setBackground(Ui.round(Palette.WHITE, 0));
        saveBar.setElevation(Ui.dp(this, 16));
        int side = Ui.dp(this, 20);
        saveBar.setPadding(side, Ui.dp(this, 12), side, Ui.dp(this, 12));
        revert = Ui.quiet(this, "되돌리기");
        revert.setOnClickListener(view -> {
            draft.clear();
            draft.putAll(saved);
            Ui.status(status, null);
            renderAll();
        });
        saveBar.addView(revert, new LinearLayout.LayoutParams(Ui.dp(this, 112), Ui.dp(this, 52)));
        save = Ui.primary(this, "착용 저장");
        save.setOnClickListener(view -> saveWearing());
        LinearLayout.LayoutParams saveParams = new LinearLayout.LayoutParams(0, Ui.dp(this, 52), 1f);
        saveParams.setMarginStart(Ui.dp(this, 10));
        saveBar.addView(save, saveParams);
        saveBar.setVisibility(View.GONE);
        frame.addBottomBar(saveBar);
    }

    /** Slides the save bar up when there is something to save and down when there is not. */
    private void showSaveBar(boolean show) {
        if (show == barShown) {
            return;
        }
        barShown = show;
        saveBar.animate().cancel();
        if (show) {
            saveBar.setVisibility(View.VISIBLE);
            saveBar.measure(View.MeasureSpec.makeMeasureSpec(frame.scroll.getWidth(), View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.UNSPECIFIED);
            int height = saveBar.getMeasuredHeight();
            frame.scroll.setClipToPadding(false);
            frame.scroll.setPadding(0, 0, 0, height);
            saveBar.setTranslationY(height);
            saveBar.animate().translationY(0).setDuration(220)
                    .setInterpolator(new android.view.animation.DecelerateInterpolator(2f)).start();
        } else {
            frame.scroll.setPadding(0, 0, 0, 0);
            saveBar.animate().translationY(saveBar.getHeight()).setDuration(160)
                    .withEndAction(() -> saveBar.setVisibility(View.GONE)).start();
        }
    }

    private int noticeOffset() {
        return barShown ? saveBar.getHeight() : 0;
    }

    private void load() {
        String token = Session.token(this);
        Async.run(this, () -> api.getCloset(token), closet -> {
                    ScreenCache.put(this, ScreenCache.CLOSET, closet);
                    apply(closet);
                },
                error -> {
                    if (!Session.restartIfUnauthorized(this, error)) {
                        showAvatar();
                        Ui.status(status, ErrorText.forError(error));
                    }
                });
    }

    private void showAvatar() {
        avatarLoading.setVisibility(View.GONE);
        avatar.setVisibility(View.VISIBLE);
        chips.setVisibility(View.VISIBLE);
        frame.hideLoading();
    }

    private void apply(JSONObject closet) {
        owned.clear();
        ownedSlot.clear();
        JSONArray items = Json.array(closet, "items");
        for (int i = 0; i < items.length(); i++) {
            JSONObject item = items.optJSONObject(i);
            String id = Json.str(item, "item_id");
            if (id == null) {
                continue;
            }
            String name = Json.str(item, "name");
            Clothes.Item known = Clothes.find(id);
            owned.put(id, name != null ? name : known != null ? known.name : id);
            ownedSlot.put(id, item.optString("slot"));
        }
        JSONObject wearing = closet.optJSONObject("wearing");
        saved.clear();
        for (String value : Clothes.SLOTS) {
            saved.put(value, Json.str(wearing, value));
        }
        draft.clear();
        draft.putAll(saved);
        renderMilestone(closet.optJSONObject("next_milestone"));
        loaded = true;
        Ui.status(status, null);
        renderAll();
        showAvatar();
    }

    private void renderMilestone(JSONObject next) {
        if (next == null) {
            milestoneTitle.setText("수집 보상 의복을 모두 받았어요");
            milestoneCount.setText("");
            milestoneBar.setFraction(1);
            return;
        }
        int target = next.optInt("collections");
        int remaining = next.optInt("remaining");
        int done = Math.max(0, target - remaining);
        Clothes.Item reward = Clothes.milestoneReward(target);
        milestoneTitle.setText((reward == null ? "다음 보상" : reward.name) + "까지 " + remaining + "회");
        milestoneCount.setText(done + " / " + target + "회");
        milestoneBar.setFraction(target <= 0 ? 0 : done / (float) target);
    }

    private void renderAll() {
        Map<String, String> outfit = new LinkedHashMap<>();
        chips.removeAllViews();
        for (String value : Clothes.SLOTS) {
            String id = draft.get(value);
            if (id != null) {
                outfit.put(value, id);
                TextView chip = Ui.chip(this, nameOf(id), Palette.WHITE, 0);
                chip.setBackground(Ui.round(0x52000000, Ui.dp(this, 999)));
                LinearLayout.LayoutParams params = Ui.lp(Ui.WRAP, Ui.WRAP);
                params.setMarginStart(Ui.dp(this, 3));
                params.setMarginEnd(Ui.dp(this, 3));
                chips.addView(chip, params);
            }
        }
        avatar.setOutfit(outfit);

        for (int i = 0; i < Clothes.SLOTS.length; i++) {
            boolean active = Clothes.SLOTS[i].equals(slot);
            Ui.segmentState(this, slotTabs[i], active);
            slotTabs[i].setContentDescription(Clothes.slotLabel(Clothes.SLOTS[i]) + (active ? ", 선택됨" : ""));
        }
        renderGrid();
        boolean changed = !changedSlots().isEmpty();
        save.setText(saving ? "저장하는 중…" : "착용 저장");
        Ui.enable(save, !saving);
        Ui.enable(revert, !saving);
        showSaveBar(loaded && (changed || saving));
    }

    private String nameOf(String id) {
        String name = owned.get(id);
        if (name != null) {
            return name;
        }
        Clothes.Item item = Clothes.find(id);
        return item == null ? id : item.name;
    }

    private List<String> slotItems() {
        List<String> ids = new ArrayList<>();
        for (Clothes.Item item : Clothes.forSlot(slot)) {
            ids.add(item.id);
        }
        for (Map.Entry<String, String> entry : ownedSlot.entrySet()) {
            if (slot.equals(entry.getValue()) && !ids.contains(entry.getKey())) {
                ids.add(entry.getKey());
            }
        }
        return ids;
    }

    private void renderGrid() {
        grid.removeAllViews();
        List<String> ids = slotItems();
        LinearLayout row = null;
        for (int i = 0; i < ids.size(); i++) {
            if (i % COLUMNS == 0) {
                row = Ui.row(this);
                row.setGravity(Gravity.TOP);
                grid.addView(Ui.top(this, row, i == 0 ? 0 : 8));
            }
            // Every cell has the same content height (two-line name box), so rows line up without
            // MATCH_PARENT, which measured unevenly inside the scroll view.
            LinearLayout.LayoutParams params = Ui.weighted(1);
            if (i % COLUMNS > 0) {
                params.setMarginStart(Ui.dp(this, 8));
            }
            row.addView(cell(ids.get(i)), params);
        }
        if (row != null) {
            for (int rest = ids.size() % COLUMNS; rest > 0 && rest < COLUMNS; rest++) {
                LinearLayout.LayoutParams params = Ui.weighted(1);
                params.setMarginStart(Ui.dp(this, 8));
                row.addView(new View(this), params);
            }
        }
    }

    private View cell(String id) {
        boolean has = owned.containsKey(id);
        boolean wearing = id.equals(draft.get(slot));
        Clothes.Item item = Clothes.find(id);
        FrameLayout frameCell = new FrameLayout(this);
        LinearLayout cell = Ui.column(this);
        cell.setGravity(Gravity.CENTER_HORIZONTAL);
        cell.setPadding(Ui.dp(this, 6), Ui.dp(this, 12), Ui.dp(this, 6), Ui.dp(this, 12));
        // Worn: red ring on pale red. Owned: white with a line. Not owned yet: flat warm gray, picture faded.
        frameCell.setBackground(Ui.pressable(wearing
                ? Ui.outlined(Palette.RED_TINT, Palette.RED, Ui.dp(this, 2), Ui.dp(this, Ui.R_BLOCK))
                : has ? Ui.outlined(Palette.WHITE, Palette.LINE, Math.max(1, Ui.dp(this, 1)), Ui.dp(this, Ui.R_BLOCK))
                : Ui.round(Palette.SURFACE, Ui.dp(this, Ui.R_BLOCK))));
        frameCell.addView(cell, new FrameLayout.LayoutParams(Ui.MATCH, Ui.WRAP));

        ImageView image = new ImageView(this);
        image.setScaleType(ImageView.ScaleType.FIT_CENTER);
        image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        Bitmap thumbnail = AssetImages.thumbnail(this, id);
        if (thumbnail != null) {
            image.setImageBitmap(thumbnail);
        } else {
            image.setImageDrawable(Icons.of(this, Icons.Type.SHIRT, Palette.MUTED, 28));
        }
        if (!has) {
            ColorMatrix gray = new ColorMatrix();
            gray.setSaturation(0);
            image.setColorFilter(new ColorMatrixColorFilter(gray));
            image.setAlpha(0.4f);
        }
        cell.addView(image, Ui.lp(Ui.dp(this, 64), Ui.dp(this, 64)));

        TextView name = Ui.text(this, nameOf(id), 14, has ? Palette.INK : Palette.MUTED, true);
        name.setGravity(Gravity.CENTER);
        name.setMinLines(2);
        name.setMaxLines(2);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        cell.addView(Ui.top(this, name, 8));
        String state = wearing ? "착용 중"
                : has ? "보유" : item != null && item.milestone > 0 ? item.milestone + "회 보상" : "미보유";
        TextView label = Ui.text(this, state, 12, wearing ? Palette.DARK_RED : Palette.MUTED, wearing);
        label.setGravity(Gravity.CENTER);
        cell.addView(Ui.top(this, label, 2));

        // Corner badge: a check on the worn item, a lock on the ones still to earn.
        if (wearing || !has) {
            ImageView badge = Ui.iconBadge(this, wearing ? Icons.Type.CHECK : Icons.Type.LOCK,
                    wearing ? Palette.WHITE : Palette.MUTED, wearing ? Palette.RED : Palette.WHITE, 24);
            FrameLayout.LayoutParams badgeParams = new FrameLayout.LayoutParams(
                    Ui.dp(this, 24), Ui.dp(this, 24), Gravity.TOP | Gravity.END);
            badgeParams.setMargins(0, Ui.dp(this, 8), Ui.dp(this, 8), 0);
            frameCell.addView(badge, badgeParams);
        }
        frameCell.setContentDescription(nameOf(id) + ", " + state);
        frameCell.setSelected(wearing);
        frameCell.setOnClickListener(view -> pick(id, has, item));
        return frameCell;
    }

    private void pick(String id, boolean has, Clothes.Item item) {
        if (saving) {
            return;
        }
        if (!has) {
            frame.notice(item != null && item.milestone > 0
                    ? "누적 수집 " + item.milestone + "회를 채우면 받을 수 있어요"
                    : "아직 가지고 있지 않은 의복이에요", noticeOffset());
            return;
        }
        draft.put(slot, id.equals(draft.get(slot)) ? null : id);
        Ui.status(status, null);
        renderAll();
    }

    private List<String> changedSlots() {
        List<String> changed = new ArrayList<>();
        for (String value : Clothes.SLOTS) {
            if (!Objects.equals(saved.get(value), draft.get(value))) {
                changed.add(value);
            }
        }
        return changed;
    }

    private void saveWearing() {
        List<String> changed = changedSlots();
        if (changed.isEmpty() || saving) {
            return;
        }
        Map<String, String> wanted = new HashMap<>(draft);
        String token = Session.token(this);
        saving = true;
        renderAll();
        JSONObject[] last = {null};
        Async.run(this, () -> {
            for (String value : changed) {
                last[0] = api.putWearing(token, new JSONObject().put("slot", value)
                        .put("item_id", wanted.get(value) == null ? JSONObject.NULL : wanted.get(value)));
            }
            return last[0];
        }, result -> {
            saving = false;
            applyWearing(result);
            renderAll();
            frame.notice("착용을 저장했어요", noticeOffset());
        }, error -> {
            if (Session.restartIfUnauthorized(this, error)) {
                return;
            }
            saving = false;
            if (last[0] != null) {
                applyWearing(last[0]);
            }
            Ui.status(status, "FORBIDDEN".equals(ErrorText.code(error))
                    ? "가지고 있지 않은 의복은 입을 수 없어요" : ErrorText.forError(error));
            renderAll();
        });
    }

    /**
     * Takes the server's wearing state as saved; keeps unsaved picks for the other slots. The tab's cached
     * closet takes it too, so coming back to this tab does not show the old outfit before the refresh.
     */
    private void applyWearing(JSONObject response) {
        JSONObject wearing = response == null ? null : response.optJSONObject("wearing");
        if (wearing == null) {
            return;
        }
        JSONObject cached = ScreenCache.get(this, ScreenCache.CLOSET, JSONObject.class);
        if (cached != null) {
            try {
                cached.put("wearing", wearing);
            } catch (JSONException ignored) {
                // "wearing" is a valid key; put only throws for a null name.
            }
        }
        for (String value : Clothes.SLOTS) {
            String server = Json.str(wearing, value);
            boolean wasPending = !Objects.equals(saved.get(value), draft.get(value));
            saved.put(value, server);
            if (!wasPending || Objects.equals(server, draft.get(value))) {
                draft.put(value, server);
            }
        }
    }
}
