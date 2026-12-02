package kr.ac.chungbuk.closet.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Small builders for code-only layouts (no XML, same as MainActivity). */
public final class Ui {
    public static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    public static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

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
        return new RippleDrawable(ColorStateList.valueOf(0x22000000), background, null);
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

    public static TextView text(Context context, CharSequence value, float sp, int color, boolean bold) {
        TextView view = new TextView(context);
        view.setText(value);
        view.setTextSize(sp);
        view.setTextColor(color);
        if (bold) {
            view.setTypeface(Typeface.DEFAULT_BOLD);
        }
        return view;
    }

    /** Heaviest available weight for big numbers. */
    public static Typeface black() {
        if (Build.VERSION.SDK_INT >= 28) {
            return Typeface.create(Typeface.DEFAULT, 900, false);
        }
        return Typeface.DEFAULT_BOLD;
    }

    /** White hero text with a soft shadow so it stays readable on the illustrations. */
    public static TextView heroText(Context context, CharSequence value, float sp, boolean bold) {
        TextView view = text(context, value, sp, Palette.WHITE, bold);
        view.setShadowLayer(dp(context, 4), 0, dp(context, 1), 0x66000000);
        return view;
    }

    public static TextView chip(Context context, CharSequence value, int textColor, int background) {
        TextView view = text(context, value, 12, textColor, true);
        view.setBackground(round(background, dp(context, 999)));
        view.setPadding(dp(context, 10), dp(context, 4), dp(context, 10), dp(context, 4));
        return view;
    }

    public static Button button(Context context, CharSequence label, int fill, int textColor, int heightDp) {
        Button button = new Button(context) {
            @Override public void setEnabled(boolean enabled) {
                super.setEnabled(enabled);
                setAlpha(enabled ? 1f : 0.45f); // custom backgrounds have no disabled state
            }
        };
        button.setAllCaps(false);
        button.setText(label);
        button.setTextSize(15);
        button.setTextColor(textColor);
        button.setTypeface(Typeface.DEFAULT_BOLD);
        button.setStateListAnimator(null);
        button.setMinHeight(0);
        button.setMinimumHeight(0);
        button.setMinWidth(0);
        button.setMinimumWidth(0);
        button.setGravity(Gravity.CENTER);
        button.setPadding(dp(context, 12), 0, dp(context, 12), 0);
        button.setBackground(pressable(round(fill, dp(context, 12))));
        button.setLayoutParams(new LinearLayout.LayoutParams(MATCH, dp(context, heightDp)));
        return button;
    }

    public static Button primary(Context context, CharSequence label) {
        return button(context, label, Palette.RED, Palette.WHITE, 48);
    }

    public static Button secondary(Context context, CharSequence label) {
        Button button = button(context, label, Palette.WHITE, Palette.RED, 48);
        button.setBackground(pressable(outlined(Palette.WHITE, Palette.RED, dp(context, 1), dp(context, 12))));
        return button;
    }

    public static void enable(View view, boolean enabled) {
        view.setEnabled(enabled);
        view.setAlpha(enabled ? 1f : 0.45f);
    }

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

    public static TextView sectionTitle(Context context, CharSequence value) {
        return text(context, value, 16, Palette.INK, true);
    }

    /** Status line for errors and notices on the white card. Hidden while empty. */
    public static void status(TextView view, CharSequence message) {
        view.setText(message == null ? "" : message);
        view.setVisibility(message == null || message.length() == 0 ? View.GONE : View.VISIBLE);
    }
}
