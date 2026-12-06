package kr.ac.chungbuk.closet.ui;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class ScreenCacheTest {
    @Test public void returnsTheLastValueForTheSameAccount() {
        ScreenCache.put("token-a", ScreenCache.MAP, "first");
        ScreenCache.put("token-a", ScreenCache.MAP, "second");
        assertEquals("second", ScreenCache.get("token-a", ScreenCache.MAP, String.class));
    }

    @Test public void anotherAccountNeverSeesTheValues() {
        ScreenCache.put("token-a", ScreenCache.POINTS, "a's points");
        assertNull(ScreenCache.get("token-b", ScreenCache.POINTS, String.class));
        ScreenCache.put("token-b", ScreenCache.HOME, "b's home");
        // The new account replaced the old one's values.
        assertNull(ScreenCache.get("token-a", ScreenCache.POINTS, String.class));
        assertEquals("b's home", ScreenCache.get("token-b", ScreenCache.HOME, String.class));
    }

    @Test public void noTokenOrWrongTypeGivesNothing() {
        ScreenCache.put("", ScreenCache.CLOSET, "ignored");
        assertNull(ScreenCache.get("", ScreenCache.CLOSET, String.class));
        ScreenCache.put("token-c", ScreenCache.CLOSET, "text");
        assertNull(ScreenCache.get("token-c", ScreenCache.CLOSET, Integer.class));
    }

    @Test public void clearingDropsTheValuesEvenForTheSameToken() {
        ScreenCache.put("token-d", ScreenCache.HOME, "d's home");
        ScreenCache.clear();
        assertNull(ScreenCache.get("token-d", ScreenCache.HOME, String.class));
    }
}
