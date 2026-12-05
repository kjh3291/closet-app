package kr.ac.chungbuk.closet.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Build;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

/**
 * Small builders for code-only layouts (no XML, same as MainActivity), and the app's design tokens.
 *
 * <p>Type: the system sans (Noto Sans KR on Android) for words, and the system condensed sans
 * ({@code sans-serif-condensed}, no font file) for every reading: temperatures, points, counts. The
 * condensed numerals are the app's one display voice, like a thermometer or a campus sign.
 * Scale (sp): 12 caption · 14 body · 15 button · 17 section · 20 sheet title · 28 hero title.
 *
 * <p>Shape: 24dp card and sheets, 16dp blocks, 14dp buttons and fields, full pills for chips and tabs.
 * Spacing steps: 4 · 8 · 12 · 16 · 24 · 32.
 */
public final class Ui {
    public static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    public static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    /** Corner radii in dp. */
    public static final int R_BUTTON = 14;
    public static final int R_BLOCK = 16;
    public static final int R_PILL = 999;

    /** Tone of a status line or chip. */
    public enum Tone { ERROR, OK, WARN, INFO }

    private Ui() {}

    public static int dp(Context context, float value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    public static GradientDrawable round(int color, float radiusPx) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(radiusPx);
        return drawable;
    }

    public static GradientDrawable outlined(int fill, int stroke, int strokePx, float radiusPx) {
        GradientDrawable drawable = round(fill, radiusPx);
        drawable.setStroke(strokePx, stroke);
        return drawable;
    }

    public static Drawable pressable(Drawable background) {
        return pressable(background, 0x1F26231F);
    }

    /** Ripple bounded by the background's own shape. */
    public static Drawable pressable(Drawable background, int ripple) {
        return new RippleDrawable(ColorStateList.valueOf(ripple), background, null);
    }

    public static LinearLayout column(Context context) {
        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    public static LinearLayout row(Context context) {
        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.HORIZONTAL);
        layout.setGravity(Gravity.CENTER_VERTICAL);
        return layout;
    }

    // ---- Type ---------------------------------------------------------------------------------

    public static TextView text(Context context, CharSequence value, float sp, int color, boolean bold) {
        TextView view = new TextView(context);
        view.setText(value);
        view.setTextSize(sp);
        view.setTextColor(color);
        view.setIncludeFontPadding(true);
        if (bold) {
            view.setTypeface(Typeface.DEFAULT_BOLD);
        }
        if (sp <= 15 && !bold) {
            view.setLineSpacing(0, 1.3f);
        }
        return view;
    }

    /** Medium weight for labels that need to stand out a little, without the weight of bold. */
    public static Typeface medium() {
        return Typeface.create("sans-serif-medium", Typeface.NORMAL);
    }

    /** Condensed bold: the display face for readings (temperatures, points, counts). */
    public static Typeface numeric() {
        return Typeface.create("sans-serif-condensed", Typeface.BOLD);
    }

    /** Condensed at the heaviest weight available, for the biggest readings. */
    public static Typeface black() {
        if (Build.VERSION.SDK_INT >= 28) {
            return Typeface.create(Typeface.create("sans-serif-condensed", Typeface.NORMAL), 800, false);
        }
        return numeric();
    }

    /** A reading set in the condensed display face, tightly tracked. */
    public static TextView reading(Context context, CharSequence value, float sp, int color) {
        TextView view = text(context, value, sp, color, false);
        view.setTypeface(sp >= 40 ? black() : numeric());
        view.setIncludeFontPadding(false);
        view.setLetterSpacing(sp >= 40 ? -0.02f : 0f);
        return view;
    }

    /** White hero text with a soft shadow so it stays readable on the illustrations. */
    public static TextView heroText(Context context, CharSequence value, float sp, boolean bold) {
        TextView view = text(context, value, sp, Palette.WHITE, bold);
        view.setShadowLayer(dp(context, 6), 0, dp(context, 1), 0x59000000);
        return view;
    }

    /** Hero page title (U3, U7, U8, U9 and the MainActivity screens). */
    public static TextView heroTitle(Context context, CharSequence value) {
        TextView view = heroText(context, value, 28, true);
        view.setLetterSpacing(-0.01f);
        view.setShadowLayer(0, 0, 0, 0);
        return view;
    }

    /** Hero sub line under a title. */
    public static TextView heroSub(Context context, CharSequence value) {
        TextView view = heroText(context, value, 14, false);
        view.setTextColor(0xE6FFFFFF);
        view.setShadowLayer(0, 0, 0, 0);
        return view;
    }

    public static TextView sectionTitle(Context context, CharSequence value) {
        TextView view = text(context, value, 17, Palette.INK, true);
        view.setLetterSpacing(-0.01f);
        return view;
    }

    /** Section title with a short trailing note (count, rule) on the right. */
    public static LinearLayout sectionHeader(Context context, CharSequence title, TextView trailing) {
        LinearLayout header = row(context);
        header.setGravity(Gravity.BOTTOM);
        header.addView(sectionTitle(context, title), weighted(1));
        if (trailing != null) {
            header.addView(trailing);
        }
        return header;
    }

    public static TextView caption(Context context, CharSequence value) {
        return text(context, value, 12, Palette.MUTED, false);
    }

    // ---- Chips, pills ---------------------------------------------------------------------------

    public static TextView chip(Context context, CharSequence value, int textColor, int background) {
        TextView view = text(context, value, 12, textColor, false);
        view.setTypeface(medium());
        view.setIncludeFontPadding(false);
        view.setGravity(Gravity.CENTER_VERTICAL);
        view.setBackground(round(background, dp(context, R_PILL)));
        view.setPadding(dp(context, 10), dp(context, 5), dp(context, 10), dp(context, 5));
        return view;
    }

    public static TextView chip(Context context, CharSequence value, Tone tone) {
        return chip(context, value, toneText(tone), toneBackground(tone));
    }

    /**
     * Frosted pill on a hero (points, coupons, background picker). The pill looks 40dp tall but the
     * touch area is 48dp: the background is inset by 4dp at the top and bottom.
     */
    public static TextView heroPill(Context context, CharSequence value, Icons.Type icon) {
        TextView view = text(context, value, 13, Palette.WHITE, false);
        view.setTypeface(medium());
        view.setGravity(Gravity.CENTER_VERTICAL);
        view.setMinHeight(dp(context, 48));
        int inset = dp(context, 4);
        view.setBackground(pressable(new android.graphics.drawable.InsetDrawable(heroGlass(context), 0, inset, 0, inset),
                0x33FFFFFF));
        view.setPadding(dp(context, 12), 0, dp(context, 14), 0);
        if (icon != null) {
            view.setCompoundDrawablesRelative(Icons.of(context, icon, Palette.WHITE, 16), null, null, null);
            view.setCompoundDrawablePadding(dp(context, 6));
        }
        return view;
    }

    /** Frosted pill behind hero controls: dark enough for white text on the light spring picture. */
    static GradientDrawable heroGlass(Context context) {
        GradientDrawable glass = round(0x40000000, dp(context, R_PILL));
        glass.setStroke(Math.max(1, dp(context, 1)), 0x40FFFFFF);
        return glass;
    }

    // ---- Buttons --------------------------------------------------------------------------------

    public static Button button(Context context, CharSequence label, int fill, int textColor, int heightDp) {
        Button button = new Button(context) {
            @Override public void setEnabled(boolean enabled) {
                super.setEnabled(enabled);
                setAlpha(enabled ? 1f : 0.4f); // custom backgrounds have no disabled state
            }
        };
        button.setAllCaps(false);
        button.setText(label);
        button.setTextSize(15);
        button.setTextColor(textColor);
        button.setTypeface(Typeface.DEFAULT_BOLD);
        button.setLetterSpacing(0f);
        button.setStateListAnimator(null);
        button.setMinHeight(0);
        button.setMinimumHeight(0);
        button.setMinWidth(0);
        button.setMinimumWidth(0);
        button.setGravity(Gravity.CENTER);
        button.setSingleLine(true);
        button.setEllipsize(TextUtils.TruncateAt.END);
        button.setPadding(dp(context, 16), 0, dp(context, 16), 0);
        button.setBackground(pressable(round(fill, dp(context, R_BUTTON))));
        button.setLayoutParams(new LinearLayout.LayoutParams(MATCH, dp(context, heightDp)));
        return button;
    }

    /** The one main action of a screen: filled CBNU Red, 52dp. */
    public static Button primary(Context context, CharSequence label) {
        Button button = button(context, label, Palette.RED, Palette.WHITE, 52);
        button.setBackground(pressable(round(Palette.RED, dp(context, R_BUTTON)), 0x40FFFFFF));
        return button;
    }

    /** A second action next to the primary one: red text on a pale red fill. */
    public static Button secondary(Context context, CharSequence label) {
        Button button = button(context, label, Palette.RED_TINT, Palette.RED, 52);
        button.setBackground(pressable(round(Palette.RED_TINT, dp(context, R_BUTTON)), 0x29B72654));
        return button;
    }

    /** Low-key action (close, cancel): ink on the warm surface. */
    public static Button quiet(Context context, CharSequence label) {
        Button button = button(context, label, Palette.SURFACE, Palette.INK, 52);
        button.setTypeface(medium());
        return button;
    }

    public static void enable(View view, boolean enabled) {
        view.setEnabled(enabled);
        view.setAlpha(enabled ? 1f : 0.4f);
    }

    // ---- Segmented choice -----------------------------------------------------------------------

    /** Track that holds a row of segment buttons (feedback, closet slots, request type). */
    public static LinearLayout segmentTrack(Context context) {
        LinearLayout track = row(context);
        track.setBackground(round(Palette.SURFACE, dp(context, R_BUTTON)));
        int pad = dp(context, 4);
        track.setPadding(pad, pad, pad, pad);
        return track;
    }

    /** A button inside {@link #segmentTrack}: clear when idle, a raised white tile when chosen. */
    public static Button segment(Context context, CharSequence label) {
        Button button = button(context, label, 0x00FFFFFF, Palette.MUTED, 48);
        button.setTextSize(14);
        button.setPadding(dp(context, 6), 0, dp(context, 6), 0);
        segmentState(context, button, false);
        return button;
    }

    public static void segmentState(Context context, Button button, boolean selected) {
        GradientDrawable tile = selected
                ? outlined(Palette.WHITE, Palette.LINE, Math.max(1, dp(context, 1)), dp(context, 11))
                : round(0x00FFFFFF, dp(context, 11));
        button.setBackground(pressable(tile));
        button.setElevation(selected ? dp(context, 1) : 0);
        button.setTextColor(selected ? Palette.INK : Palette.MUTED);
        button.setTypeface(selected ? Typeface.DEFAULT_BOLD : medium());
        button.setSelected(selected);
    }

    // ---- Fields ---------------------------------------------------------------------------------

    /** Text field: warm fill, a red outline while focused. */
    public static void field(Context context, EditText input) {
        StateListDrawable states = new StateListDrawable();
        states.addState(new int[]{android.R.attr.state_focused},
                outlined(Palette.WHITE, Palette.RED, dp(context, 2), dp(context, R_BUTTON)));
        states.addState(new int[]{}, outlined(Palette.SURFACE, Palette.SURFACE, dp(context, 2), dp(context, R_BUTTON)));
        input.setBackground(states);
        input.setTextColor(Palette.INK);
        input.setHintTextColor(Palette.TAB_IDLE);
        input.setTextSize(16);
        input.setMinHeight(dp(context, 52));
        input.setPadding(dp(context, 16), dp(context, 14), dp(context, 16), dp(context, 14));
    }

    // ---- Blocks ---------------------------------------------------------------------------------

    /** Warm filled block for grouped content (notes, details, empty states). */
    public static LinearLayout block(Context context) {
        LinearLayout block = column(context);
        block.setBackground(round(Palette.SURFACE, dp(context, R_BLOCK)));
        int pad = dp(context, 16);
        block.setPadding(pad, dp(context, 14), pad, dp(context, 14));
        return block;
    }

    /** Icon in a filled circle, for list rows and headers. */
    public static ImageView iconBadge(Context context, Icons.Type icon, int color, int background, int sizeDp) {
        ImageView badge = new ImageView(context);
        badge.setBackground(round(background, dp(context, R_PILL)));
        badge.setScaleType(ImageView.ScaleType.CENTER);
        badge.setImageDrawable(Icons.of(context, icon, color, Math.round(sizeDp * 0.5f)));
        badge.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        badge.setLayoutParams(new LinearLayout.LayoutParams(dp(context, sizeDp), dp(context, sizeDp)));
        return badge;
    }

    /** Empty state: a quiet icon and one line that says what to do next. */
    public static LinearLayout empty(Context context, Icons.Type icon, CharSequence message) {
        LinearLayout box = column(context);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setBackground(round(Palette.SURFACE, dp(context, R_BLOCK)));
        box.setPadding(dp(context, 20), dp(context, 22), dp(context, 20), dp(context, 22));
        ImageView image = iconBadge(context, icon, Palette.MUTED, Palette.WHITE, 44);
        box.addView(image);
        TextView text = text(context, message, 14, Palette.MUTED, false);
        text.setGravity(Gravity.CENTER);
        box.addView(top(context, text, 10));
        return box;
    }

    /** Small trailing chevron for rows that open something. */
    public static ImageView chevron(Context context, int color) {
        ImageView view = new ImageView(context);
        view.setImageDrawable(Icons.of(context, Icons.Type.CHEVRON, color, 18));
        view.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        view.setLayoutParams(new LinearLayout.LayoutParams(dp(context, 18), dp(context, 18)));
        return view;
    }

    // ---- Layout params --------------------------------------------------------------------------

    public static LinearLayout.LayoutParams lp(int width, int height) {
        return new LinearLayout.LayoutParams(width, height);
    }

    public static LinearLayout.LayoutParams weighted(float weight) {
        return new LinearLayout.LayoutParams(0, WRAP, weight);
    }

    public static <T extends View> T top(Context context, T view, int marginDp) {
        ViewGroup.LayoutParams params = view.getLayoutParams();
        LinearLayout.LayoutParams linear = params instanceof LinearLayout.LayoutParams
                ? (LinearLayout.LayoutParams) params : new LinearLayout.LayoutParams(
                params == null ? MATCH : params.width, params == null ? WRAP : params.height);
        linear.topMargin = dp(context, marginDp);
        view.setLayoutParams(linear);
        return view;
    }

    /** Space that takes the rest of a vertical layout so the last button sits at the bottom. */
    /** Indeterminate spinner in the given color, hidden from screen readers (the container says what loads). */
    public static ProgressBar spinner(Context context, int color) {
        ProgressBar spinner = new ProgressBar(context);
        spinner.setIndeterminateTintList(ColorStateList.valueOf(color));
        spinner.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return spinner;
    }

    public static View filler(Context context) {
        View view = new View(context);
        view.setLayoutParams(new LinearLayout.LayoutParams(MATCH, 0, 1f));
        return view;
    }

    public static View divider(Context context) {
        View view = new View(context);
        view.setBackgroundColor(Palette.LINE);
        view.setLayoutParams(new LinearLayout.LayoutParams(MATCH, Math.max(1, dp(context, 1))));
        return view;
    }

    /** Divider that starts after a leading badge, so list rows read as one group. */
    public static View insetDivider(Context context, int startDp) {
        View view = divider(context);
        LinearLayout.LayoutParams params = (LinearLayout.LayoutParams) view.getLayoutParams();
        params.setMarginStart(dp(context, startDp));
        return view;
    }

    // ---- Status lines ---------------------------------------------------------------------------

    /** Status line for errors and notices on the white card: a tinted block with an icon. Hidden while empty. */
    public static TextView statusView(Context context) {
        TextView view = text(context, "", 14, Palette.ERROR_TEXT, false);
        view.setGravity(Gravity.CENTER_VERTICAL);
        view.setPadding(dp(context, 14), dp(context, 12), dp(context, 14), dp(context, 12));
        view.setCompoundDrawablePadding(dp(context, 10));
        view.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        tone(view, Tone.ERROR);
        status(view, null);
        return view;
    }

    /** Recolors a {@link #statusView} (or any text) for success, warning or error. */
    public static void tone(TextView view, Tone tone) {
        Context context = view.getContext();
        view.setTextColor(toneText(tone));
        view.setBackground(round(toneBackground(tone), dp(context, 12)));
        Icons.Type icon = tone == Tone.OK ? Icons.Type.CHECK : Icons.Type.ALERT;
        view.setCompoundDrawablesRelative(Icons.of(context, icon, toneText(tone), 18), null, null, null);
    }

    static int toneText(Tone tone) {
        switch (tone) {
            case OK: return Palette.OK_TEXT;
            case WARN: return Palette.WARN_TEXT;
            case INFO: return Palette.INK;
            default: return Palette.ERROR_TEXT;
        }
    }

    static int toneBackground(Tone tone) {
        switch (tone) {
            case OK: return Palette.OK_BG;
            case WARN: return Palette.WARN_BG;
            case INFO: return Palette.SURFACE;
            default: return Palette.ERROR_BG;
        }
    }

    /** Shows or hides a status line. Hidden while empty. */
    public static void status(TextView view, CharSequence message) {
        view.setText(message == null ? "" : message);
        view.setVisibility(message == null || message.length() == 0 ? View.GONE : View.VISIBLE);
    }

    // ---- Motion ---------------------------------------------------------------------------------

    /**
     * Content arriving after a load: a short fade with a small rise. Uses the system animator scale,
     * so it is instant when the person turned animations off.
     */
    public static void arrive(View view, long delayMs) {
        view.animate().cancel();
        view.setAlpha(0f);
        view.setTranslationY(dp(view.getContext(), 10));
        view.animate().alpha(1f).translationY(0).setStartDelay(delayMs).setDuration(280)
                .setInterpolator(new android.view.animation.DecelerateInterpolator(1.6f)).start();
    }
}
