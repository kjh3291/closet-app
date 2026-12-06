package kr.ac.chungbuk.closet.home;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class DeviceLocationTest {
    private static final long T = 1_765_000_000_000L;

    @Test public void takesANewFixThatIsAsAccurate() {
        assertTrue(DeviceLocation.replaces(T + 5_000, 8f, T, 8f));
        assertTrue(DeviceLocation.replaces(T + 5_000, 5f, T, 8f));
    }

    @Test public void keepsAPreciseFixOverARoughNetworkFix() {
        // GPS 8m, then a network fix 40s later at 60m: the dot would jump, so keep GPS.
        assertFalse(DeviceLocation.replaces(T + 40_000, 60f, T, 8f));
    }

    @Test public void takesARoughFixOnceThePreciseOneIsOld() {
        // GPS stopped (indoors): after two minutes the network fix is better than nothing new.
        assertTrue(DeviceLocation.replaces(T + DeviceLocation.NEWER_MS + 1, 60f, T, 8f));
    }

    @Test public void ignoresAnOlderFix() {
        assertFalse(DeviceLocation.replaces(T - 1_000, 3f, T, 8f));
    }

    @Test public void unknownAccuracyNeverBeatsAKnownOne() {
        assertFalse(DeviceLocation.replaces(T + 5_000, Float.MAX_VALUE, T, 8f));
        assertTrue(DeviceLocation.replaces(T + 5_000, 8f, T, Float.MAX_VALUE));
    }
}
