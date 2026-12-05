package kr.ac.chungbuk.closet.reward;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.time.Instant;

public class CouponsTest {
    private static final Instant NOW = Instant.parse("2026-12-03T00:00:00Z");

    @Test public void expiredStatusIsShownAsExpired() {
        assertTrue(CouponsActivity.isExpired("EXPIRED", Instant.parse("2026-12-10T14:59:59Z"), NOW));
        assertFalse(CouponsActivity.isExpired("ISSUED", Instant.parse("2026-12-10T14:59:59Z"), NOW));
        assertTrue(CouponsActivity.isExpired("ISSUED", Instant.parse("2026-12-02T14:59:59Z"), NOW));
    }

    @Test public void splitsEightCharacterCodes() {
        assertEquals("7KQ2 M9XA", CouponsActivity.spaced("7KQ2M9XA"));
        assertEquals("ABC", CouponsActivity.spaced("ABC"));
    }
}
