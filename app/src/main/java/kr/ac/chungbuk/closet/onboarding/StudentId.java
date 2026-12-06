package kr.ac.chungbuk.closet.onboarding;

/**
 * 학번 (^[0-9]{10}$) and its login PIN (^[0-9]{4}$) for A16·A17. Optional at setup, but a 학번
 * always goes with a PIN. The PIN is only sent, never stored or logged.
 */
public final class StudentId {
    public static final String FORMAT_MESSAGE = "학번은 숫자 10자리로 적어 주세요.";
    public static final String PIN_MESSAGE = "PIN은 숫자 4자리로 적어 주세요.";

    private StudentId() {}

    /** The typed value without surrounding spaces, or null when the field was left empty. */
    public static String normalize(String typed) {
        String value = typed == null ? "" : typed.trim();
        return value.isEmpty() ? null : value;
    }

    public static boolean isValid(String value) {
        return digits(value, 10);
    }

    public static boolean isValidPin(String value) {
        return digits(value, 4);
    }

    private static boolean digits(String value, int length) {
        if (value == null || value.length() != length) {
            return false;
        }
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c < '0' || c > '9') {
                return false;
            }
        }
        return true;
    }
}
