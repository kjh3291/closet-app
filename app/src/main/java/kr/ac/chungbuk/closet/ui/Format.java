package kr.ac.chungbuk.closet.ui;

import java.util.Locale;

/** Number formatting shared by the screens. */
public final class Format {
    private Format() {}

    /** 1350 → "1,350P" */
    public static String points(int points) {
        return String.format(Locale.KOREA, "%,dP", points);
    }

    /** 100 → "+100P", -1000 → "-1,000P", 0 → "0P" */
    public static String signedPoints(int points) {
        return points > 0 ? "+" + points(points) : points(points);
    }

    /** 1.6 → "1.6℃", -0.04 → "0.0℃" */
    public static String temp(double celsius) {
        return one(celsius) + "℃";
    }

    /** Offsets keep their sign: 0.5 → "+0.5", -1 → "-1.0", 0 → "0.0" */
    public static String offset(double celsius) {
        String value = one(celsius);
        return value.startsWith("-") || value.equals("0.0") ? value : "+" + value;
    }

    private static String one(double value) {
        double rounded = Math.round(value * 10) / 10.0;
        if (rounded == 0) {
            rounded = 0; // drop the sign of -0.0
        }
        return String.format(Locale.US, "%.1f", rounded);
    }
}
