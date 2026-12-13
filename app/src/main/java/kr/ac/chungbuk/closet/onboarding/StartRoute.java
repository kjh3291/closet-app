package kr.ac.chungbuk.closet.onboarding;

/** Which start screen MainActivity opens when no other screen was asked for. */
public enum StartRoute {
    /** Step 1: 학번·PIN login or sign-up. */
    LOGIN,
    /** Step 2: 키·체중·스타일·수집 권한. */
    SETUP,
    /** Step 3: 자주 가는 곳 on the sensor map (A18). Finished or skipped → {@link #PLACES_DONE} true. */
    PLACES,
    HOME;

    /**
     * Local key for step 3. Step 2 stores false when it is saved, so a restart in the middle opens step 3
     * again; [완료]·[건너뛰기] (or a server without A18) store true. An account set up before step 3 existed
     * has no key at all and goes straight home: step 3 is never forced on it.
     */
    public static final String PLACES_DONE = "places_done";

    /**
     * No token → step 1 (also after a logout or a 401 restart). A token without a stored setup, or a
     * setup asked for explicitly (home found no styles on the server) → step 2. A saved step 2 whose
     * step 3 is still open ({@code placesPending}) → step 3. Otherwise home.
     */
    public static StartRoute of(boolean hasToken, boolean hasStoredSetup, boolean setupRequested,
                                boolean placesPending) {
        if (!hasToken) {
            return LOGIN;
        }
        if (setupRequested || !hasStoredSetup) {
            return SETUP;
        }
        return placesPending ? PLACES : HOME;
    }

    /** {@code places_done} as stored: false only between saving step 2 and leaving step 3. */
    public static boolean placesPending(boolean hasPlacesKey, boolean placesDone) {
        return hasPlacesKey && !placesDone;
    }

    /**
     * Where step 2 goes once A2 succeeded and A3 was read. A3 without {@code favorite_sensor_ids} (an
     * older or rolled-back server, {@code serverHasPlaces} false) cannot store places, so step 3 is not
     * shown at all.
     */
    public static StartRoute afterSetup(boolean serverHasPlaces) {
        return serverHasPlaces ? PLACES : HOME;
    }

    /** The step after this one. Both buttons of step 3 ([완료], also when A18 fails, and [건너뛰기]) go home. */
    public StartRoute next() {
        switch (this) {
            case LOGIN: return SETUP;
            case SETUP: return PLACES;
            default: return HOME;
        }
    }

    /**
     * [이전]. Step 3 returns to step 2. Step 2 has no way back: its token was already created or logged
     * in, and leaving that account is the U10 logout.
     */
    public StartRoute back() {
        return this == PLACES ? SETUP : this;
    }

    /** "1/3", "2/3", "3/3" for the start steps; null for home. */
    public String progress() {
        return this == HOME ? null : (ordinal() + 1) + "/3";
    }
}
