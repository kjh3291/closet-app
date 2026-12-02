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
        container.addView(bar, new LinearLayout.LayoutParams(Ui.MATCH, Ui.dp(activity, 64)));
        for (Tab tab : Tab.values()) {
            boolean active = tab == selected;
            int color = active ? Palette.RED : Palette.TAB_IDLE;
            LinearLayout item = Ui.column(activity);
            item.setGravity(Gravity.CENTER);
            item.setBackground(Ui.pressable(Ui.round(Palette.WHITE, 0)));
            ImageView icon = new ImageView(activity);
            icon.setImageDrawable(Icons.of(activity, tab.icon, color, 22));
            item.addView(icon, new LinearLayout.LayoutParams(Ui.dp(activity, 22), Ui.dp(activity, 22)));
            TextView label = Ui.text(activity, tab.label, 11, color, active);
            label.setPadding(0, Ui.dp(activity, 3), 0, 0);
            item.addView(label, new LinearLayout.LayoutParams(Ui.WRAP, Ui.WRAP));
            item.setContentDescription(active ? tab.label + ", 선택됨" : tab.label);
            item.setSelected(active);
            item.setOnClickListener(view -> open(activity, tab));
            bar.addView(item, new LinearLayout.LayoutParams(0, Ui.MATCH, 1f));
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
