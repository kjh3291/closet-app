package kr.ac.chungbuk.closet.onboarding;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class StartRouteTest {
    @Test public void noTokenAlwaysStartsAtTheLogin() {
        assertEquals(StartRoute.LOGIN, StartRoute.of(false, false, false, false));
        assertEquals(StartRoute.LOGIN, StartRoute.of(false, true, false, false));
        assertEquals(StartRoute.LOGIN, StartRoute.of(false, true, true, false));
        assertEquals(StartRoute.LOGIN, StartRoute.of(false, true, false, true));
    }

    @Test public void tokenWithoutSetupOrAskedForSetupGoesToStepTwo() {
        assertEquals(StartRoute.SETUP, StartRoute.of(true, false, false, false));
        assertEquals(StartRoute.SETUP, StartRoute.of(true, true, true, false));
        assertEquals(StartRoute.SETUP, StartRoute.of(true, false, false, true));
        assertEquals(StartRoute.SETUP, StartRoute.of(true, true, true, true));
    }

    @Test public void finishedSetupGoesHome() {
        assertEquals(StartRoute.HOME, StartRoute.of(true, true, false, false));
    }

    @Test public void restartInTheMiddleOfStepThreeOpensStepThreeAgain() {
        assertEquals(StartRoute.PLACES, StartRoute.of(true, true, false, true));
    }

    @Test public void placesDoneDecidesWhetherStepThreeIsOpen() {
        // Step 2 saved, step 3 not left yet.
        assertTrue(StartRoute.placesPending(true, false));
        // [완료] or [건너뛰기] stored true.
        assertFalse(StartRoute.placesPending(true, true));
        // Set up before step 3 existed: no key, so step 3 is never forced.
        assertFalse(StartRoute.placesPending(false, false));
        assertEquals(StartRoute.HOME, StartRoute.of(true, true, false, StartRoute.placesPending(false, false)));
    }

    @Test public void serverWithoutTheFavoritesFieldSkipsStepThree() {
        assertEquals(StartRoute.PLACES, StartRoute.afterSetup(true));
        assertEquals(StartRoute.HOME, StartRoute.afterSetup(false));
    }

    @Test public void nextGoesOneToTwoToThreeToHome() {
        assertEquals(StartRoute.SETUP, StartRoute.LOGIN.next());
        assertEquals(StartRoute.PLACES, StartRoute.SETUP.next());
        // [완료] (A18 failing included) and [건너뛰기] both leave step 3 for home.
        assertEquals(StartRoute.HOME, StartRoute.PLACES.next());
        assertEquals(StartRoute.HOME, StartRoute.HOME.next());
    }

    @Test public void backFromStepThreeReturnsToStepTwoOnly() {
        assertEquals(StartRoute.SETUP, StartRoute.PLACES.back());
        assertEquals(StartRoute.SETUP, StartRoute.SETUP.back());
        assertEquals(StartRoute.LOGIN, StartRoute.LOGIN.back());
    }

    @Test public void progressCountsThreeSteps() {
        assertEquals("1/3", StartRoute.LOGIN.progress());
        assertEquals("2/3", StartRoute.SETUP.progress());
        assertEquals("3/3", StartRoute.PLACES.progress());
        assertNull(StartRoute.HOME.progress());
    }
}
