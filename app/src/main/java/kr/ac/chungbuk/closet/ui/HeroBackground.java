package kr.ac.chungbuk.closet.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;

/**
 * Hero background: four campus season illustrations (assets/backgrounds/) or AUTO by month.
 * The choice is stored on the device and shared by the home, closet and collect-result heroes.
 */
public final class HeroBackground {
    public enum Choice {
        AUTO("자동 (계절에 맞춰)", null),
        SPRING("봄", "spring"),
        SUMMER("여름", "summer"),
        AUTUMN("가을", "autumn"),
        WINTER("겨울", "winter");

        public final String label;
        final String file;

        Choice(String label, String file) {
            this.label = label;
            this.file = file;
        }
    }

    private static final String PREFS = "closet-ui";
    private static final String KEY = "hero_background";

    private HeroBackground() {}

    public static Choice seasonForMonth(int month) {
        if (month >= 3 && month <= 5) return Choice.SPRING;
        if (month >= 6 && month <= 8) return Choice.SUMMER;
        if (month >= 9 && month <= 11) return Choice.AUTUMN;
        return Choice.WINTER;
    }

    public static Choice resolve(Choice choice, int month) {
        return choice == Choice.AUTO ? seasonForMonth(month) : choice;
    }

    public static String assetPath(Choice season) {
        return "backgrounds/" + season.file + ".png";
    }

    public static Choice saved(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        try {
            return Choice.valueOf(prefs.getString(KEY, Choice.AUTO.name()));
        } catch (IllegalArgumentException e) {
            return Choice.AUTO;
        }
    }

    public static void save(Context context, Choice choice) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, choice.name()).apply();
    }

    public static Bitmap bitmap(Context context) {
        return AssetImages.load(context, assetPath(resolve(saved(context), KoreanTime.month())), true);
    }

    public static void choose(Activity activity, Runnable changed) {
        Choice current = saved(activity);
        Choice[] choices = Choice.values();
        String[] labels = new String[choices.length];
        for (int i = 0; i < choices.length; i++) {
            labels[i] = choices[i].label;
        }
        new AlertDialog.Builder(activity)
                .setTitle("배경 바꾸기")
                .setSingleChoiceItems(labels, current.ordinal(), (dialog, which) -> {
                    save(activity, choices[which]);
                    dialog.dismiss();
                    changed.run();
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }
}
