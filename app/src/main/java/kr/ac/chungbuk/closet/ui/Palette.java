package kr.ac.chungbuk.closet.ui;

/**
 * App colors. Brand colors follow the CBNU palette (Red #B72654, Dark Gray #5E5D5C, Light Gray #D3D0C8);
 * the neutrals are warm grays taken from that Light Gray instead of a cool slate. Band colors live in
 * {@link Bands}. Text colors keep 4.5:1 on white and on {@link #SURFACE}.
 */
public final class Palette {
    public static final int RED = 0xFFB72654;
    public static final int DARK_RED = 0xFF8E163C;
    public static final int DARK_GRAY = 0xFF5E5D5C;
    public static final int LIGHT_GRAY = 0xFFD3D0C8;

    public static final int WHITE = 0xFFFFFFFF;
    /** Body text. Warm, from CBNU Dark Gray deepened (13.9:1 on white). */
    public static final int INK = 0xFF26231F;
    /** Secondary text (6.1:1 on white, 5.6:1 on SURFACE). */
    public static final int MUTED = 0xFF625E58;
    public static final int TAB_IDLE = 0xFF6E6A63;
    /** Filled controls, empty states and grouped blocks on the white card. */
    public static final int SURFACE = 0xFFF5F3EF;
    /** Pressed or selected neutral fill. */
    public static final int SURFACE_STRONG = 0xFFEBE8E2;
    public static final int LINE = 0xFFE6E2DA;
    public static final int RED_TINT = 0xFFFBEEF2;
    public static final int RED_LINE = 0xFFF1CCD8;
    public static final int TRACK = 0xFFEAE6DF;

    public static final int OK_TEXT = 0xFF17734A;
    public static final int OK_BG = 0xFFE4F4EA;
    public static final int WARN_TEXT = 0xFF8A4F06;
    public static final int WARN_BG = 0xFFFDF0DC;
    public static final int ERROR_TEXT = DARK_RED;
    public static final int ERROR_BG = RED_TINT;

    /** Sensor freshness colors on the map (A5 state). */
    public static final int FRESH = 0xFF17734A;
    public static final int STALE = 0xFFB26A00;
    public static final int NO_DATA = 0xFF8A867F;

    /** Dark notice pill and scrims. */
    public static final int NOTICE = 0xF02B2724;

    private Palette() {}
}
