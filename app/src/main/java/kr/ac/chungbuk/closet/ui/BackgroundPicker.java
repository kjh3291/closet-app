package kr.ac.chungbuk.closet.ui;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.drawable.ColorDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * "배경 바꾸기" sheet: AUTO on top, then the four seasons as preview cards in a 2×2 grid.
 * Tapping a card saves the choice, closes the dialog and runs the callback.
 */
final class BackgroundPicker {
    /** Preview height per width, close to the hero's visible area on a phone. */
    private static final float PREVIEW_RATIO = 0.78f;

    private final Activity activity;
    private final Runnable changed;
    private final Dialog dialog;
    private final HeroBackground.Choice current;

    private BackgroundPicker(Activity activity, Runnable changed) {
        this.activity = activity;
        this.changed = changed;
        this.dialog = new Dialog(activity);
        this.current = HeroBackground.saved(activity);
    }

    static void show(Activity activity, Runnable changed) {
        new BackgroundPicker(activity, changed).open();
    }

    private void open() {
        LinearLayout panel = Ui.column(activity);
        panel.setBackground(Ui.round(Palette.WHITE, dp(24)));
        panel.setPadding(dp(20), dp(22), dp(20), dp(16));

        panel.addView(Ui.text(activity, "배경 바꾸기", 19, Palette.INK, true));
        panel.addView(Ui.top(activity, Ui.text(activity, "홈·옷장·수집 결과 화면 위쪽에 보여요", 13, Palette.MUTED, false), 4));

        int month = KoreanTime.month();
        HeroBackground.Choice now = HeroBackground.seasonForMonth(month);
        panel.addView(Ui.top(activity, autoCard(now), 18));

        HeroBackground.Choice[] seasons = {
                HeroBackground.Choice.SPRING, HeroBackground.Choice.SUMMER,
                HeroBackground.Choice.AUTUMN, HeroBackground.Choice.WINTER,
        };
        for (int row = 0; row < 2; row++) {
            LinearLayout line = Ui.row(activity);
            line.setGravity(Gravity.TOP);
            for (int column = 0; column < 2; column++) {
                View card = seasonCard(seasons[row * 2 + column]);
                LinearLayout.LayoutParams params = Ui.weighted(1);
                if (column == 0) {
                    params.rightMargin = dp(6);
                } else {
                    params.leftMargin = dp(6);
                }
                line.addView(card, params);
            }
            panel.addView(Ui.top(activity, line, 12));
        }

        TextView close = Ui.text(activity, "닫기", 15, Palette.MUTED, true);
        close.setGravity(Gravity.CENTER);
        close.setBackground(Ui.pressable(Ui.round(Palette.WHITE, dp(12))));
        close.setPadding(0, dp(12), 0, dp(12));
        close.setOnClickListener(view -> dialog.dismiss());
        panel.addView(Ui.top(activity, close, 10));

        ScrollView scroll = new ScrollView(activity);
        scroll.setClipToPadding(false);
        scroll.addView(panel, new FrameLayout.LayoutParams(Ui.MATCH, Ui.WRAP));
        FrameLayout root = new FrameLayout(activity);
        root.setPadding(dp(20), dp(24), dp(20), dp(24));
        root.addView(scroll, new FrameLayout.LayoutParams(Ui.MATCH, Ui.WRAP, Gravity.CENTER));

        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(root);
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(0));
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        dialog.show();
    }

    /** Full-width row: current season preview, "자동" and which season it shows now. */
    private View autoCard(HeroBackground.Choice now) {
        boolean selected = current == HeroBackground.Choice.AUTO;
        LinearLayout card = Ui.row(activity);
        card.setPadding(dp(8), dp(8), dp(14), dp(8));
        frame(card, selected);

        ImageView preview = preview(now, false);
        card.addView(preview, new LinearLayout.LayoutParams(dp(88), dp(64)));

        LinearLayout texts = Ui.column(activity);
        texts.setPadding(dp(14), 0, dp(8), 0);
        texts.addView(Ui.text(activity, "자동", 15, Palette.INK, true));
        texts.addView(Ui.top(activity,
                Ui.text(activity, "계절에 맞춰 바뀌어요 · 지금은 " + now.label, 12, Palette.MUTED, false), 3));
        card.addView(texts, Ui.weighted(1));

        if (selected) {
            card.addView(checkBadge(), new LinearLayout.LayoutParams(dp(24), dp(24)));
        }
        bind(card, HeroBackground.Choice.AUTO, "자동, 계절에 맞춰 바뀌는 배경", selected);
        return card;
    }

    /** Grid cell: preview on top, season name below. */
    private View seasonCard(HeroBackground.Choice season) {
        boolean selected = current == season;
        LinearLayout card = Ui.column(activity);
        card.setPadding(dp(6), dp(6), dp(6), dp(10));
        frame(card, selected);

        FrameLayout top = new FrameLayout(activity);
        top.addView(preview(season, true), new FrameLayout.LayoutParams(Ui.MATCH, Ui.WRAP));
        if (selected) {
            FrameLayout.LayoutParams badge = new FrameLayout.LayoutParams(dp(24), dp(24), Gravity.TOP | Gravity.END);
            badge.setMargins(0, dp(6), dp(6), 0);
            top.addView(checkBadge(), badge);
        }
        card.addView(top, new LinearLayout.LayoutParams(Ui.MATCH, Ui.WRAP));

        TextView name = Ui.text(activity, season.label, 14, selected ? Palette.RED : Palette.INK, true);
        name.setPadding(dp(4), dp(8), 0, 0);
        card.addView(name);
        bind(card, season, season.label + " 배경", selected);
        return card;
    }

    private ImageView preview(HeroBackground.Choice season, boolean keepRatio) {
        ImageView image = keepRatio ? new ImageView(activity) {
            @Override protected void onMeasure(int widthSpec, int heightSpec) {
                int width = MeasureSpec.getSize(widthSpec);
                setMeasuredDimension(width, Math.round(width * PREVIEW_RATIO));
            }
        } : new ImageView(activity);
        image.setScaleType(ImageView.ScaleType.CENTER_CROP);
        image.setBackground(Ui.round(Palette.SURFACE, dp(14)));
        image.setClipToOutline(true);
        image.setImageBitmap(HeroBackground.preview(activity, season));
        image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return image;
    }

    private ImageView checkBadge() {
        ImageView badge = new ImageView(activity);
        badge.setBackground(Ui.round(Palette.RED, dp(12)));
        badge.setScaleType(ImageView.ScaleType.CENTER);
        badge.setImageDrawable(Icons.of(activity, Icons.Type.CHECK, Palette.WHITE, 14));
        return badge;
    }

    private void frame(View card, boolean selected) {
        card.setBackground(Ui.pressable(selected
                ? Ui.outlined(Palette.RED_TINT, Palette.RED, dp(2), dp(18))
                : Ui.outlined(Palette.WHITE, Palette.LINE, Math.max(1, dp(1)), dp(18))));
    }

    private void bind(View card, HeroBackground.Choice choice, String description, boolean selected) {
        card.setContentDescription(selected ? description + ", 선택됨" : description);
        card.setSelected(selected);
        card.setOnClickListener(view -> {
            dialog.dismiss();
            if (choice != current) {
                HeroBackground.save(activity, choice);
                changed.run();
            }
        });
    }

    private int dp(float value) {
        return Ui.dp(activity, value);
    }
}
