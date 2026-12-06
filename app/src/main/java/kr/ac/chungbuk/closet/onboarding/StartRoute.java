package kr.ac.chungbuk.closet.onboarding;

/** Which start screen MainActivity opens when no other screen was asked for. */
public enum StartRoute {
    /** Step 1: 학번·PIN login or sign-up. */
    LOGIN,
    /** Step 2: 키·체중·스타일·수집 권한. */
    SETUP,
    HOME;

    /**
     * No token → step 1 (also after a logout or a 401 restart). A token without a stored setup, or a
     * setup asked for explicitly (home found no styles on the server) → step 2. Otherwise home.
     */
    public static StartRoute of(boolean hasToken, boolean hasStoredSetup, boolean setupRequested) {
        if (!hasToken) {
            return LOGIN;
        }
        return setupRequested || !hasStoredSetup ? SETUP : HOME;
    }
}
