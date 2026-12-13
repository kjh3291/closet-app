package kr.ac.chungbuk.closet.home;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import kr.ac.chungbuk.closet.ui.PendingRequestIdTest;

import org.junit.Test;

public class PointCooldownTest {
    private static final long MINUTE = 60_000L;

    @Test public void countsDownFromTheLastPaidCollection() {
        long earned = 1_000_000L;
        assertEquals(60 * MINUTE, PointCooldown.remainingMs(earned, earned));
        assertEquals(28 * MINUTE, PointCooldown.remainingMs(earned, earned + 32 * MINUTE));
        assertEquals(0, PointCooldown.remainingMs(earned, earned + 60 * MINUTE));
        assertEquals(0, PointCooldown.remainingMs(earned, earned + 3 * 60 * MINUTE));
    }

    @Test public void noRecordMeansNoWait() {
        assertEquals(0, PointCooldown.remainingMs(0, 5 * MINUTE));
    }

    @Test public void roundsMinutesUpAndNeverShowsZero() {
        assertEquals("28분 후 적립", PointCooldown.waitLabel(27 * MINUTE + 1));
        assertEquals("1분 후 적립", PointCooldown.waitLabel(5_000));
        assertEquals("60분 후 적립", PointCooldown.waitLabel(60 * MINUTE));
    }

    @Test public void logoutForgetsEverySensor() {
        PendingRequestIdTest.FakePrefs prefs = new PendingRequestIdTest.FakePrefs();
        prefs.values.put("sensor-1", 1_000L);
        prefs.values.put("sensor-2", 2_000L);
        assertTrue(PointCooldown.clear(prefs));
        assertTrue(prefs.values.isEmpty());
    }
}
