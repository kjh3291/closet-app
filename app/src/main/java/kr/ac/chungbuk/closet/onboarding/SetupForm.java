package kr.ac.chungbuk.closet.onboarding;

/**
 * U1 start setup is one form, and both [가입하고 시작하기] and [학번으로 로그인] need all of it before
 * any network call: 학번·PIN → 키·체중 → at least one style → collection permissions. The first
 * problem in that order is the one shown.
 */
public final class SetupForm {
    public static final String HEIGHT_WEIGHT_MESSAGE = "키와 체중에 양수를 입력해 주세요.";
    public static final String STYLE_MESSAGE = "선호 스타일을 1개 이상 선택해 주세요.";
    public static final String PERMISSION_MESSAGE = "수집 권한을 허용해야 시작할 수 있어요. 허용한 뒤 다시 눌러 주세요.";

    /** The message to show, or null when the form is complete. */
    public final String error;
    /** The normalized 학번, the body band from 키·체중; set only when {@link #error} is null. */
    public final String studentId;
    public final ProfileInput.BmiBand band;

    private SetupForm(String error, String studentId, ProfileInput.BmiBand band) {
        this.error = error;
        this.studentId = studentId;
        this.band = band;
    }

    public static SetupForm check(String typedStudentId, String pin, String height, String weight,
                                  int styleCount, boolean permissionsGranted) {
        String studentId = StudentId.normalize(typedStudentId);
        String studentError = StudentId.saveError(studentId, pin, true);
        if (studentError != null) {
            return failed(studentError);
        }
        ProfileInput.BmiBand band;
        try {
            band = ProfileInput.bmiBand(Double.parseDouble(height), Double.parseDouble(weight));
        } catch (IllegalArgumentException | NullPointerException e) {
            return failed(HEIGHT_WEIGHT_MESSAGE);
        }
        if (styleCount < 1) {
            return failed(STYLE_MESSAGE);
        }
        if (!permissionsGranted) {
            return failed(PERMISSION_MESSAGE);
        }
        return new SetupForm(null, studentId, band);
    }

    private static SetupForm failed(String error) {
        return new SetupForm(error, null, null);
    }
}
