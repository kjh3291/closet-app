package kr.ac.chungbuk.closet.onboarding;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

/** Start step 2 checks the whole form in one order, before A2. */
public class SetupFormTest {
    @Test public void completeFormPassesWithTheBand() {
        SetupForm form = SetupForm.check("170", "60", 1, true);
        assertNull(form.error);
        assertEquals(ProfileInput.BmiBand.NORMAL, form.band);
    }

    @Test public void heightAndWeightComeFirst() {
        assertEquals(SetupForm.HEIGHT_WEIGHT_MESSAGE, SetupForm.check("", "60", 0, false).error);
        assertEquals(SetupForm.HEIGHT_WEIGHT_MESSAGE, SetupForm.check("170", "", 0, false).error);
        assertEquals(SetupForm.HEIGHT_WEIGHT_MESSAGE, SetupForm.check("-170", "60", 0, false).error);
        assertEquals(SetupForm.HEIGHT_WEIGHT_MESSAGE, SetupForm.check(".", "60", 0, false).error);
        assertEquals(SetupForm.HEIGHT_WEIGHT_MESSAGE, SetupForm.check(null, null, 1, true).error);
    }

    @Test public void thenStylesThenPermissions() {
        assertEquals(SetupForm.STYLE_MESSAGE, SetupForm.check("170", "60", 0, false).error);
        assertEquals(SetupForm.PERMISSION_MESSAGE, SetupForm.check("170", "60", 3, false).error);
    }
}
