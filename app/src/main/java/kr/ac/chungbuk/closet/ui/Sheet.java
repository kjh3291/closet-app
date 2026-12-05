package kr.ac.chungbuk.closet.ui;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * Bottom sheet built on a plain Dialog (no AndroidX): white panel with 24dp top corners that slides up
 * from the bottom edge. Used for the background picker and the coupon exchange steps, so choices and
 * confirmations look the same everywhere instead of falling back to the system AlertDialog.
 */
public final class Sheet {
    public final Dialog dialog;
    /** Add the sheet's content here. */
    public final LinearLayout panel;
    private final Activity activity;

    private Sheet(Activity activity) {
        this.activity = activity;
        // Full-window translucent theme instead of a floating dialog, so the sheet reaches the bottom edge
        // and the navigation bar area is drawn by the sheet itself.
        this.dialog = new Dialog(activity, android.R.style.Theme_Translucent_NoTitleBar);
        this.panel = Ui.column(activity);
    }

    /** Creates an empty sheet with a grab handle and an optional title and sub line. */
    public static Sheet create(Activity activity, CharSequence title, CharSequence subtitle) {
        Sheet sheet = new Sheet(activity);
        sheet.build(title, subtitle);
        return sheet;
    }

    /**
     * Two-button confirmation. The primary button runs {@code confirm}; the quiet one only closes.
     */
    public static Sheet confirm(Activity activity, CharSequence title, CharSequence message,
                                CharSequence cancelLabel, CharSequence confirmLabel, Runnable confirm) {
        Sheet sheet = create(activity, title, null);
        if (message != null) {
            TextView body = Ui.text(activity, message, 15, Palette.MUTED, false);
            body.setLineSpacing(0, 1.4f);
            sheet.panel.addView(Ui.top(activity, body, 8));
        }
        sheet.actions(cancelLabel, null, confirmLabel, confirm);
        return sheet;
    }

    private void build(CharSequence title, CharSequence subtitle) {
        GradientDrawable background = new GradientDrawable();
        background.setColor(Palette.WHITE);
        float radius = dp(24);
        background.setCornerRadii(new float[]{radius, radius, radius, radius, 0, 0, 0, 0});
        panel.setBackground(background);
        panel.setPadding(dp(20), dp(10), dp(20), dp(16));

        View handle = new View(activity);
        handle.setBackground(Ui.round(Palette.LINE, dp(2)));
        LinearLayout.LayoutParams handleParams = new LinearLayout.LayoutParams(dp(36), dp(4));
        handleParams.gravity = Gravity.CENTER_HORIZONTAL;
        handleParams.bottomMargin = dp(14);
        panel.addView(handle, handleParams);

        if (title != null) {
            TextView heading = Ui.text(activity, title, 20, Palette.INK, true);
            heading.setLetterSpacing(-0.01f);
            if (Build.VERSION.SDK_INT >= 28) {
                heading.setAccessibilityHeading(true);
            }
            panel.addView(heading);
        }
        if (subtitle != null) {
            panel.addView(Ui.top(activity, Ui.text(activity, subtitle, 14, Palette.MUTED, false), 4));
        }
    }

    /**
     * Adds a quiet cancel button and a primary button side by side. Either label may be null to leave
     * that button out. Both close the sheet before running their action.
     */
    public void actions(CharSequence quietLabel, Runnable quietAction, CharSequence primaryLabel, Runnable primary) {
        LinearLayout row = Ui.row(activity);
        if (quietLabel != null) {
            Button quiet = Ui.quiet(activity, quietLabel);
            quiet.setOnClickListener(view -> {
                dialog.dismiss();
                if (quietAction != null) {
                    quietAction.run();
                }
            });
            row.addView(quiet, new LinearLayout.LayoutParams(0, dp(52), primaryLabel == null ? 1f : 0.8f));
        }
        if (primaryLabel != null) {
            Button main = Ui.primary(activity, primaryLabel);
            main.setOnClickListener(view -> {
                dialog.dismiss();
                if (primary != null) {
                    primary.run();
                }
            });
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, dp(52), 1.2f);
            if (quietLabel != null) {
                params.setMarginStart(dp(10));
            }
            row.addView(main, params);
        }
        panel.addView(Ui.top(activity, row, 24));
    }

    public void show() {
        ScrollView scroll = new ScrollView(activity);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.addView(panel, new FrameLayout.LayoutParams(Ui.MATCH, Ui.WRAP));
        FrameLayout root = new FrameLayout(activity);
        root.addView(scroll, new FrameLayout.LayoutParams(Ui.MATCH, Ui.WRAP, Gravity.BOTTOM));
        // Scrim behind the sheet; tapping it closes the sheet, like the system sheets.
        root.setBackgroundColor(0x73000000);
        root.setOnClickListener(view -> dialog.dismiss());
        panel.setClickable(true);

        int basePadding = panel.getPaddingBottom();
        root.setOnApplyWindowInsetsListener((view, insets) -> {
            int bottom;
            if (Build.VERSION.SDK_INT >= 30) {
                bottom = insets.getInsets(WindowInsets.Type.systemBars()).bottom;
            } else {
                bottom = legacyBottom(insets);
            }
            panel.setPadding(panel.getPaddingLeft(), panel.getPaddingTop(), panel.getPaddingRight(),
                    basePadding + bottom);
            return insets;
        });

        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(root);
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(0));
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            window.setGravity(Gravity.BOTTOM);
            window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND
                    | WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS
                    | WindowManager.LayoutParams.FLAG_TRANSLUCENT_NAVIGATION);
            // The legacy translucent theme leaves the bar backgrounds to the system (black); draw them here.
            window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
            if (Build.VERSION.SDK_INT >= 30) {
                window.setDecorFitsSystemWindows(false);
                // Dialog windows stop at the system bars by default; let the scrim and sheet run under them.
                WindowManager.LayoutParams attributes = window.getAttributes();
                attributes.setFitInsetsTypes(0);
                attributes.layoutInDisplayCutoutMode =
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
                window.setAttributes(attributes);
            } else {
                window.addFlags(WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN);
            }
            setBarColors(window);
            window.setWindowAnimations(0);
        }
        dialog.setOnShowListener(shown -> {
            root.getBackground().setAlpha(0);
            android.animation.ObjectAnimator.ofInt(root.getBackground(), "alpha", 0, 255).setDuration(200).start();
            scroll.setTranslationY(Math.max(scroll.getHeight(), dp(320)));
            scroll.animate().translationY(0).setDuration(260)
                    .setInterpolator(new DecelerateInterpolator(2f)).start();
        });
        dialog.show();
    }

    /** Transparent status bar over the scrim and a white navigation bar under the sheet (before API 35). */
    @SuppressWarnings("deprecation")
    private static void setBarColors(Window window) {
        if (Build.VERSION.SDK_INT < 35) {
            window.setStatusBarColor(0);
            window.setNavigationBarColor(Palette.WHITE);
        }
        if (Build.VERSION.SDK_INT >= 30) {
            android.view.WindowInsetsController controller = window.getInsetsController();
            if (controller != null) {
                controller.setSystemBarsAppearance(android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS,
                        android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                                | android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);
            }
        } else {
            window.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        }
    }

    @SuppressWarnings("deprecation")
    private static int legacyBottom(WindowInsets insets) {
        return insets.getSystemWindowInsetBottom();
    }

    private int dp(float value) {
        return Ui.dp(activity, value);
    }
}
