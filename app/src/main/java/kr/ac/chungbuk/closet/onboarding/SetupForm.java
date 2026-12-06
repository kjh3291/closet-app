package kr.ac.chungbuk.closet.onboarding;

/**
 * Start step 2 (after the 학번 login or sign-up): everything is required before A2, checked in this
 * order: 키·체중 → at least one style → collection permissions. The first problem is the one shown.
 */
public final class SetupForm {
    public static final String HEIGHT_WEIGHT_MESSAGE = "키와 체중에 양수를 입력해 주세요.";
    public static final String STYLE_MESSAGE = "선호 스타일을 1개 이상 선택해 주세요.";
    public static final String PERMISSION_MESSAGE = "수집 권한을 허용해야 시작할 수 있어요. 허용한 뒤 다시 눌러 주세요.";

    /** The message to show, or null when the form is complete. */
    public final String error;
    /** The body band from 키·체중; set only when {@link #error} is null. */
    public final ProfileInput.BmiBand band;

    private SetupForm(String error, ProfileInput.BmiBand band) {
        this.error = error;
        this.band = band;
    }

    public static SetupForm check(String height, String weight, int styleCount, boolean permissionsGranted) {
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
        return new SetupForm(null, band);
    }

    private static SetupForm failed(String error) {
        return new SetupForm(error, null);
    }
}
