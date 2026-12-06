package kr.ac.chungbuk.closet.home;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.time.Instant;

public class SensorStateTest {
    private static final Instant NOW = Instant.parse("2026-12-06T05:00:00Z");

    @Test public void keepsFreshWithinTheHour() {
        assertEquals("FRESH", SensorState.at("FRESH", Instant.parse("2026-12-06T04:00:00Z"), NOW));
        assertEquals("FRESH", SensorState.at("FRESH", Instant.parse("2026-12-06T04:59:00Z"), NOW));
    }

    @Test public void turnsAnOldFreshValueStale() {
        assertEquals("STALE", SensorState.at("FRESH", Instant.parse("2026-12-06T03:59:59Z"), NOW));
    }

    @Test public void keepsAFutureMeasurementFreshLikeTheServer() {
        assertEquals("FRESH", SensorState.at("FRESH", Instant.parse("2026-12-06T05:03:00Z"), NOW));
    }

    @Test public void leavesOtherStatesAlone() {
        assertEquals("STALE", SensorState.at("STALE", Instant.parse("2026-12-06T04:50:00Z"), NOW));
        assertEquals("NO_DATA", SensorState.at("NO_DATA", null, NOW));
        assertEquals("FRESH", SensorState.at("FRESH", null, NOW));
        assertEquals("NO_DATA", SensorState.at(null, null, NOW));
    }
}
