package kr.ac.chungbuk.closet.ui;

/**
 * Feel-temperature bands B1~B6 (openapi Band, design 3.5: lower bound inclusive, upper exclusive).
 * Each band has one temperature-meaning color, kept here so every screen uses the same one.
 */
public final class Bands {
    private Bands() {}

    public static String of(double feelTempC) {
        if (feelTempC < -5) return "B1";
        if (feelTempC < 0) return "B2";
        if (feelTempC < 5) return "B3";
        if (feelTempC < 10) return "B4";
        if (feelTempC < 15) return "B5";
        return "B6";
    }

    /** Text color on white. All pass 4.5:1 contrast on #FFFFFF. */
    public static int color(String band) {
        if (band == null) return Palette.DARK_GRAY;
        switch (band) {
            case "B1": return 0xFF3646A0;
            case "B2": return 0xFF1F6FA8;
            case "B3": return 0xFF157A6D;
            case "B4": return 0xFF4D7A1F;
            case "B5": return 0xFF9A6412;
            case "B6": return 0xFFC2410C;
            default: return Palette.DARK_GRAY;
        }
    }

    public static String range(String band) {
        if (band == null) return "";
        switch (band) {
            case "B1": return "-5℃ 미만";
            case "B2": return "-5~0℃";
            case "B3": return "0~5℃";
            case "B4": return "5~10℃";
            case "B5": return "10~15℃";
            case "B6": return "15℃ 이상";
            default: return "";
        }
    }

    /** "B3 · 0~5℃" */
    public static String label(String band) {
        String range = range(band);
        return range.isEmpty() ? String.valueOf(band) : band + " · " + range;
    }
}
