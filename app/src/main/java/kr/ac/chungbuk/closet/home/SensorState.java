package kr.ac.chungbuk.closet.home;

import java.time.Duration;
import java.time.Instant;

/**
 * The A5 state as of now. The server marks a sensor FRESH when it was measured within the last hour, but a
 * map the tab kept from earlier (or one that could not be refreshed) still says FRESH after that hour has
 * passed; showing it as "최신" then would be wrong, so such a value turns STALE here by the same rule.
 */
public final class SensorState {
    public static final String FRESH = "FRESH";
    public static final String STALE = "STALE";
    public static final String NO_DATA = "NO_DATA";
    /** Same limit as the server (closet-server lib/user/sensors.ts FRESH_MS) and the map legend. */
    static final Duration FRESH_FOR = Duration.ofHours(1);

    private SensorState() {}

    /** The server's state, made STALE when a FRESH value was measured more than an hour before now. */
    public static String at(String serverState, Instant measuredAt, Instant now) {
        if (serverState == null || serverState.isEmpty()) {
            return NO_DATA;
        }
        if (FRESH.equals(serverState) && measuredAt != null
                && Duration.between(measuredAt, now).compareTo(FRESH_FOR) > 0) {
            return STALE;
        }
        return serverState;
    }
}
