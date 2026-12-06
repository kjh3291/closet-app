package kr.ac.chungbuk.closet.ui;

import android.app.Activity;
import android.content.Intent;
import android.view.Gravity;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import kr.ac.chungbuk.closet.closet.ClosetActivity;
import kr.ac.chungbuk.closet.home.HomeActivity;
import kr.ac.chungbuk.closet.home.MapActivity;
import kr.ac.chungbuk.closet.reward.PointsActivity;

/** Four bottom tabs: 홈·지도·옷장·포인트. The selected tab is CBNU Red. Home stays at the bottom of the stack. */
public final class BottomTabs {
    public enum Tab {
        HOME("홈", Icons.Type.HOME),
        MAP("지도", Icons.Type.MAP),
        CLOSET("옷장", Icons.Type.SHIRT),
        POINTS("포인트", Icons.Type.COINS);

        final String label;
        final Icons.Type icon;

        Tab(String label, Icons.Type icon) {
            this.label = label;
            this.icon = icon;
        }
    }

    private BottomTabs() {}

    static Class<? extends Activity> target(Tab tab) {
        switch (tab) {
            case MAP: return MapActivity.class;
            case CLOSET: return ClosetActivity.class;
            case POINTS: return PointsActivity.class;
            default: return HomeActivity.class;
        }
    }

    static LinearLayout create(Activity activity, Tab selected) {
        LinearLayout container = Ui.column(activity);
        container.setBackgroundColor(Palette.WHITE);
        container.addView(Ui.divider(activity));
        LinearLayout bar = Ui.row(activity);
        bar.setPadding(Ui.dp(activity, 8), 0, Ui.dp(activity, 8), 0);
        container.addView(bar, new LinearLayout.LayoutParams(Ui.MATCH, Ui.dp(activity, 68)));
        for (Tab tab : Tab.values()) {
            boolean active = tab == selected;
            int color = active ? Palette.RED : Palette.TAB_IDLE;
            LinearLayout item = Ui.column(activity);
            item.setGravity(Gravity.CENTER);
            item.setBackground(Ui.pressable(Ui.round(Palette.WHITE, Ui.dp(activity, 16))));
            // Selected tab: the icon sits on a pale red pill, so the choice reads without relying on color alone.
            ImageView icon = new ImageView(activity);
            icon.setScaleType(ImageView.ScaleType.CENTER);
            icon.setImageDrawable(Icons.of(activity, tab.icon, color, 22));
            icon.setBackground(active ? Ui.round(Palette.RED_TINT, Ui.dp(activity, 999)) : null);
            icon.setImportantForAccessibility(android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            item.addView(icon, new LinearLayout.LayoutParams(Ui.dp(activity, 56), Ui.dp(activity, 30)));
            TextView label = Ui.text(activity, tab.label, 12, color, active);
            if (!active) {
                label.setTypeface(Ui.medium());
            }
            label.setIncludeFontPadding(false);
            label.setPadding(0, Ui.dp(activity, 4), 0, 0);
            label.setImportantForAccessibility(android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            item.addView(label, new LinearLayout.LayoutParams(Ui.WRAP, Ui.WRAP));
            item.setContentDescription(active ? tab.label + ", 선택됨" : tab.label);
            item.setSelected(active);
            item.setOnClickListener(view -> open(activity, tab));
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, Ui.dp(activity, 60), 1f);
            bar.addView(item, params);
        }
        return container;
    }

    /** Opens a tab. Other tabs replace each other on top of home, so back always returns home. */
    @SuppressWarnings("deprecation")
    public static void open(Activity from, Tab tab) {
        Class<? extends Activity> target = target(tab);
        if (from.getClass() == target) {
            return;
        }
        from.startActivity(new Intent(from, target)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP));
        if (!(from instanceof HomeActivity)) {
            from.finish();
        }
        from.overridePendingTransition(0, 0);
    }

    /** Back to home, clearing the screens above it. */
    public static void home(Activity from) {
        from.startActivity(new Intent(from, HomeActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP));
        from.finish();
    }
}
