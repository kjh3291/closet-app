package kr.ac.chungbuk.closet.onboarding;

/**
 * 학번 (^[0-9]{10}$) and its login PIN (^[0-9]{4}$) for A16·A17. Optional at setup, but a 학번
 * always goes with a PIN. The PIN is only sent, never stored or logged.
 */
public final class StudentId {
    public static final String FORMAT_MESSAGE = "학번은 숫자 10자리로 적어 주세요.";
    public static final String PIN_MESSAGE = "PIN은 숫자 4자리로 적어 주세요.";
    public static final String REQUIRED_MESSAGE = "학번과 PIN을 입력해 주세요.";

    public static final String LOGOUT_WITHOUT_STUDENT_ID =
            "학번을 등록하지 않아서 로그아웃하면 이 계정으로 다시 들어올 수 없어요. 로그아웃할까요?";
    public static final String LOGOUT_WITH_STUDENT_ID = "로그아웃할까요? 다시 들어오려면 학번과 PIN이 필요해요.";

    private StudentId() {}

    /**
     * U10 logout confirmation. Without a 학번 (A3 student_id null, or A3 not loaded) the account
     * cannot be reached again, so that warning wins when unsure.
     */
    public static String logoutMessage(String registeredStudentId) {
        return registeredStudentId == null ? LOGOUT_WITHOUT_STUDENT_ID : LOGOUT_WITH_STUDENT_ID;
    }

    /** The typed value without surrounding spaces, or null when the field was left empty. */
    public static String normalize(String typed) {
        String value = typed == null ? "" : typed.trim();
        return value.isEmpty() ? null : value;
    }

    /**
     * Checks the 학번·PIN fields before [저장] calls any API. Setup is the sign-up, so both are
     * {@code required} there; in settings both empty keeps the current registration (accounts made
     * before A16 may have none), but a 학번 still always goes with its PIN.
     *
     * @param studentId the normalized 학번 ({@link #normalize}), null when empty
     * @return the message to show, or null when the fields may be saved
     */
    public static String saveError(String studentId, String pin, boolean required) {
        boolean noPin = pin == null || pin.isEmpty();
        if (studentId == null && noPin) {
            return required ? REQUIRED_MESSAGE : null;
        }
        if (required && (studentId == null || noPin)) {
            return REQUIRED_MESSAGE;
        }
        if (!isValid(studentId)) {
            return FORMAT_MESSAGE;
        }
        return isValidPin(pin) ? null : PIN_MESSAGE;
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
