package kr.ac.chungbuk.closet.ui;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * B-plan screen frame: a hero on top (white text), a white card that overlaps the hero by 24dp with
 * 24dp top corners, and the four bottom tabs. Photo heroes use the season illustration with a dark
 * gradient; the others use CBNU Red with faint isotherm lines ({@link Isotherms}).
 */
public final class ScreenFrame {
    public final FrameLayout heroContent;
    public final LinearLayout card;
    public final ScrollView scroll;
    private final Activity activity;
    private final FrameLayout hero;
    private final ImageView heroImage;
    private final boolean photo;
    /** Holds the scrolling page; bottom bars and notices float over its lower edge. */
    private final FrameLayout body;
    private TextView notice;
    private final Runnable hideNotice = this::hideNotice;
    /** White cover with a spinner over the card while the first data loads. */
    private FrameLayout loadingCover;

    private ScreenFrame(Activity activity, FrameLayout hero, FrameLayout heroContent, LinearLayout card,
                        ScrollView scroll, ImageView heroImage, boolean photo, FrameLayout body) {
        this.activity = activity;
        this.hero = hero;
        this.body = body;
        this.heroContent = heroContent;
        this.card = card;
        this.scroll = scroll;
        this.heroImage = heroImage;
        this.photo = photo;
    }

    /**
     * @param tab selected bottom tab, or null for a screen without tabs
     * @param heroDp hero height below the status bar (330 for the main heroes)
     * @param photo true to show the season background
     */
    public static ScreenFrame install(Activity activity, BottomTabs.Tab tab, int heroDp, boolean photo) {
        LinearLayout root = Ui.column(activity);
        root.setBackgroundColor(Palette.WHITE);

        ScrollView scroll = new ScrollView(activity);
        scroll.setFillViewport(true);
        LinearLayout column = Ui.column(activity);
        scroll.addView(column, new ScrollView.LayoutParams(Ui.MATCH, Ui.WRAP));

        FrameLayout hero = new FrameLayout(activity);
        if (photo) {
            hero.setBackgroundColor(Palette.RED);
        } else {
            hero.setBackground(new Isotherms(activity.getResources().getDisplayMetrics().density));
        }
        ImageView image = new ImageView(activity);
        image.setScaleType(ImageView.ScaleType.CENTER_CROP);
        image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        hero.addView(image, new FrameLayout.LayoutParams(Ui.MATCH, Ui.MATCH));
        if (photo) {
            View shade = new View(activity);
            shade.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[]{0xB3140A0E, 0x6B140A0E, 0x52140A0E, 0x8C140A0E}));
            hero.addView(shade, new FrameLayout.LayoutParams(Ui.MATCH, Ui.MATCH));
        }
        HeroContent content = new HeroContent(activity);
        content.setClipToPadding(false);
        int side = Ui.dp(activity, 20);
        int top = Ui.dp(activity, 12);
        int bottom = Ui.dp(activity, 44);
        content.setPadding(side, top, side, bottom);
        hero.addView(content, new FrameLayout.LayoutParams(Ui.MATCH, Ui.MATCH));
        int heroHeight = Ui.dp(activity, heroDp);
        column.addView(hero, new LinearLayout.LayoutParams(Ui.MATCH, heroHeight));

        LinearLayout card = Ui.column(activity);
        GradientDrawable cardBackground = new GradientDrawable();
        cardBackground.setColor(Palette.WHITE);
        float radius = Ui.dp(activity, 24);
        cardBackground.setCornerRadii(new float[]{radius, radius, radius, radius, 0, 0, 0, 0});
        card.setBackground(cardBackground);
        int cardBottom = Ui.dp(activity, 20);
        card.setPadding(Ui.dp(activity, 20), Ui.dp(activity, 24), Ui.dp(activity, 20), cardBottom);
        // WRAP (not 0) with weight 1: when the page is shorter than the screen, fillViewport measures the
        // column again at the screen height, and a 0-height weighted child then gets "screen − hero" while
        // its -24dp overlap is not counted, so a page within 24dp of the screen height came out short and
        // its last row was squeezed (home "오늘 수집 적립" drew at 38dp). Measuring the content first keeps
        // the card at least as tall as its content and lets the weight only add the leftover space.
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(Ui.MATCH, Ui.WRAP, 1f);
        cardParams.topMargin = -Ui.dp(activity, 24);
        column.addView(card, cardParams);

        FrameLayout body = new FrameLayout(activity);
        body.addView(scroll, new FrameLayout.LayoutParams(Ui.MATCH, Ui.MATCH));
        root.addView(body, new LinearLayout.LayoutParams(Ui.MATCH, 0, 1f));
        View tabs = tab == null ? null : BottomTabs.create(activity, tab);
        if (tabs != null) {
            root.addView(tabs, new LinearLayout.LayoutParams(Ui.MATCH, Ui.WRAP));
        }
        activity.setContentView(root);
        drawBehindSystemBars(activity);

        // The hero is heroDp tall below the status bar, or taller when its content needs more room (a larger
        // system font size or a narrow screen), so big readings such as the point balance are not cut off.
        int[] statusTopNow = {0};
        int[] contentNeeds = {0};
        Runnable sizeHero = () -> {
            int height = Math.max(heroHeight + statusTopNow[0], contentNeeds[0]);
            LinearLayout.LayoutParams heroParams = (LinearLayout.LayoutParams) hero.getLayoutParams();
            if (heroParams.height != height) {
                heroParams.height = height;
                hero.setLayoutParams(heroParams);
            }
        };
        content.onNaturalHeight = needs -> {
            if (needs != contentNeeds[0]) {
                contentNeeds[0] = needs;
                content.post(sizeHero);
            }
        };

        root.setOnApplyWindowInsetsListener((view, insets) -> {
            int statusTop;
            int navBottom;
            int keyboard;
            if (Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets bars = insets.getInsets(
                        WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                statusTop = bars.top;
                navBottom = bars.bottom;
                keyboard = insets.getInsets(WindowInsets.Type.ime()).bottom;
            } else {
                statusTop = legacyTop(insets);
                navBottom = 0;
                keyboard = legacyBottom(insets);
            }
            statusTopNow[0] = statusTop;
            sizeHero.run();
            content.setPadding(side, top + statusTop, side, bottom);
            if (tabs != null) {
                tabs.setPadding(0, 0, 0, navBottom);
            } else {
                card.setPadding(card.getPaddingLeft(), card.getPaddingTop(), card.getPaddingRight(),
                        cardBottom + navBottom);
            }
            root.setPadding(0, 0, 0, Math.max(0, keyboard - navBottom));
            return insets;
        });

        ScreenFrame frame = new ScreenFrame(activity, hero, content, card, scroll, image, photo, body);
        frame.refreshBackground();
        return frame;
    }

    /**
     * The hero's content box. While measuring, it first finds the height its children take when nothing
     * limits it (their natural height) and reports it, so the hero can grow for a larger system font size
     * or a narrow screen. The normal measure runs right after and gives the children their real sizes back,
     * so the check needs no extra layout pass (an earlier version asked for one after every layout).
     */
    static final class HeroContent extends FrameLayout {
        java.util.function.IntConsumer onNaturalHeight;

        HeroContent(android.content.Context context) {
            super(context);
        }

        @Override protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            if (onNaturalHeight != null && MeasureSpec.getMode(widthMeasureSpec) != MeasureSpec.UNSPECIFIED) {
                int width = MeasureSpec.getSize(widthMeasureSpec) - getPaddingLeft() - getPaddingRight();
                if (width > 0) {
                    onNaturalHeight.accept(naturalHeight(width) + getPaddingTop() + getPaddingBottom());
                }
            }
            super.onMeasure(widthMeasureSpec, heightMeasureSpec);
        }

        /**
         * Tallest child when nothing limits its height. Children that fill the hero (a weighted avatar)
         * count only their fixed parts, so the hero never shrinks below heroDp because of them.
         */
        private int naturalHeight(int width) {
            int tallest = 0;
            for (int i = 0; i < getChildCount(); i++) {
                View child = getChildAt(i);
                if (child.getVisibility() == View.GONE) {
                    continue;
                }
                LayoutParams params = (LayoutParams) child.getLayoutParams();
                int childWidth = params.width >= 0 ? params.width
                        : Math.max(0, width - params.leftMargin - params.rightMargin);
                child.measure(MeasureSpec.makeMeasureSpec(childWidth, MeasureSpec.EXACTLY),
                        MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
                int height = params.height >= 0 ? params.height : child.getMeasuredHeight();
                tallest = Math.max(tallest, height + params.topMargin + params.bottomMargin);
            }
            return tallest;
        }
    }

    /**
     * Covers the card with a spinner until the screen's first data arrives, so a half-filled card is not
     * shown. Call {@link #hideLoading()} when the data (or an error to show) is in place.
     */
    public void showLoading() {
        if (loadingCover == null) {
            loadingCover = new FrameLayout(activity);
            GradientDrawable background = new GradientDrawable();
            background.setColor(Palette.WHITE);
            float radius = Ui.dp(activity, 24);
            background.setCornerRadii(new float[]{radius, radius, radius, radius, 0, 0, 0, 0});
            loadingCover.setBackground(background);
            loadingCover.setClickable(true); // the half-built card underneath cannot be pressed
            loadingCover.setContentDescription("불러오는 중");
            loadingCover.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
            View spinner = Ui.spinner(activity, Palette.RED);
            FrameLayout.LayoutParams spinnerParams = new FrameLayout.LayoutParams(
                    Ui.dp(activity, 36), Ui.dp(activity, 36), Gravity.TOP | Gravity.CENTER_HORIZONTAL);
            spinnerParams.topMargin = Ui.dp(activity, 64);
            loadingCover.addView(spinner, spinnerParams);
            body.addView(loadingCover, new FrameLayout.LayoutParams(Ui.MATCH, Ui.MATCH));
            hero.addOnLayoutChangeListener((view, l, t, r, b, ol, ot, or, ob) -> placeLoadingCover());
            scroll.setOnScrollChangeListener((view, x, y, oldX, oldY) -> placeLoadingCover());
        }
        loadingCover.animate().cancel();
        loadingCover.setAlpha(1f);
        loadingCover.setVisibility(View.VISIBLE);
        placeLoadingCover();
    }

    /** Fades the loading cover out. Does nothing when it is not shown. */
    public void hideLoading() {
        if (loadingCover == null || loadingCover.getVisibility() != View.VISIBLE) {
            return;
        }
        loadingCover.animate().cancel();
        loadingCover.animate().alpha(0f).setDuration(160)
                .withEndAction(() -> loadingCover.setVisibility(View.GONE)).start();
    }

    /** Keeps the cover over the card: from where the card overlaps the hero down to the bottom. */
    private void placeLoadingCover() {
        if (loadingCover == null) {
            return;
        }
        FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) loadingCover.getLayoutParams();
        int top = Math.max(0, hero.getBottom() - Ui.dp(activity, 24) - scroll.getScrollY());
        if (params.topMargin != top) {
            params.topMargin = top;
            loadingCover.setLayoutParams(params);
        }
    }

    /** Reloads the hero illustration after the background choice changes. */
    public void refreshBackground() {
        if (!photo) {
            heroImage.setImageDrawable(null);
            return;
        }
        Bitmap bitmap = HeroBackground.bitmap(activity);
        heroImage.setImageBitmap(bitmap);
    }

    /** Pins a bar to the bottom of the page, above the tabs. The caller shows and hides it. */
    public void addBottomBar(View bar) {
        body.addView(bar, new FrameLayout.LayoutParams(Ui.MATCH, Ui.WRAP, Gravity.BOTTOM));
    }

    /**
     * Short dark notice near the bottom. A new notice replaces the current one at once instead of
     * queueing like a Toast.
     *
     * @param bottomPx distance from the bottom of the page, e.g. above a visible bottom bar
     */
    public void notice(CharSequence message, int bottomPx) {
        if (notice == null) {
            notice = Ui.text(activity, "", 14, Palette.WHITE, false);
            notice.setTypeface(Ui.medium());
            notice.setGravity(Gravity.CENTER);
            notice.setBackground(Ui.round(Palette.NOTICE, Ui.dp(activity, 999)));
            int side = Ui.dp(activity, 18);
            notice.setPadding(side, Ui.dp(activity, 12), side, Ui.dp(activity, 12));
            notice.setElevation(Ui.dp(activity, 6));
            notice.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
            notice.setAlpha(0f);
            notice.setVisibility(View.GONE);
            body.addView(notice, new FrameLayout.LayoutParams(Ui.WRAP, Ui.WRAP,
                    Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL));
        }
        FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) notice.getLayoutParams();
        params.bottomMargin = bottomPx + Ui.dp(activity, 12);
        notice.setLayoutParams(params);
        notice.setText(message);
        notice.removeCallbacks(hideNotice);
        notice.animate().cancel();
        boolean wasHidden = notice.getVisibility() != View.VISIBLE;
        notice.setVisibility(View.VISIBLE);
        notice.bringToFront();
        if (wasHidden) {
            notice.setTranslationY(Ui.dp(activity, 8));
        }
        notice.animate().alpha(1f).translationY(0).setDuration(160).start();
        notice.postDelayed(hideNotice, 1600);
    }

    private void hideNotice() {
        notice.animate().alpha(0f).translationY(Ui.dp(activity, 4)).setDuration(180)
                .withEndAction(() -> notice.setVisibility(View.GONE)).start();
    }

    @SuppressWarnings("deprecation")
    private static int legacyTop(WindowInsets insets) {
        return insets.getSystemWindowInsetTop();
    }

    @SuppressWarnings("deprecation")
    private static int legacyBottom(WindowInsets insets) {
        return insets.getSystemWindowInsetBottom();
    }

    /** Hero runs under a transparent status bar with white icons; the white tab bar keeps dark icons. */
    @SuppressWarnings("deprecation")
    private static void drawBehindSystemBars(Activity activity) {
        Window window = activity.getWindow();
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        if (Build.VERSION.SDK_INT < 35) {
            window.setStatusBarColor(Color.TRANSPARENT);
            window.setNavigationBarColor(Palette.WHITE);
        }
        if (Build.VERSION.SDK_INT >= 30) {
            window.setDecorFitsSystemWindows(false);
            WindowInsetsController controller = window.getInsetsController();
            if (controller != null) {
                controller.setSystemBarsAppearance(WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS,
                        WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                                | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);
            }
        } else {
            window.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        }
    }
}
