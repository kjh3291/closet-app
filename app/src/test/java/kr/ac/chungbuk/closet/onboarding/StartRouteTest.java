package kr.ac.chungbuk.closet.onboarding;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class StartRouteTest {
    @Test public void noTokenAlwaysStartsAtTheLogin() {
        assertEquals(StartRoute.LOGIN, StartRoute.of(false, false, false));
        assertEquals(StartRoute.LOGIN, StartRoute.of(false, true, false));
        assertEquals(StartRoute.LOGIN, StartRoute.of(false, true, true));
    }

    @Test public void tokenWithoutSetupOrAskedForSetupGoesToStepTwo() {
        assertEquals(StartRoute.SETUP, StartRoute.of(true, false, false));
        assertEquals(StartRoute.SETUP, StartRoute.of(true, true, true));
    }

    @Test public void finishedSetupGoesHome() {
        assertEquals(StartRoute.HOME, StartRoute.of(true, true, false));
    }
}
