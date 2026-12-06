package kr.ac.chungbuk.closet.onboarding;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

/** Both setup buttons check the whole form in one order, before any network call. */
public class SetupFormTest {
    private static final String ID = "2021040030";

    @Test public void completeFormPassesWithTheBand() {
        SetupForm form = SetupForm.check(" " + ID + " ", "1234", "170", "60", 1, true);
        assertNull(form.error);
        assertEquals(ID, form.studentId);
        assertEquals(ProfileInput.BmiBand.NORMAL, form.band);
    }

    @Test public void studentIdAndPinComeFirst() {
        assertEquals(StudentId.REQUIRED_MESSAGE, SetupForm.check("", "", "", "", 0, false).error);
        assertEquals(StudentId.REQUIRED_MESSAGE, SetupForm.check(ID, "", "170", "60", 1, true).error);
        assertEquals(StudentId.FORMAT_MESSAGE, SetupForm.check("123", "1234", "", "", 0, false).error);
        assertEquals(StudentId.PIN_MESSAGE, SetupForm.check(ID, "12", "", "", 0, false).error);
    }

    @Test public void thenHeightAndWeight() {
        assertEquals(SetupForm.HEIGHT_WEIGHT_MESSAGE, SetupForm.check(ID, "1234", "", "60", 0, false).error);
        assertEquals(SetupForm.HEIGHT_WEIGHT_MESSAGE, SetupForm.check(ID, "1234", "170", "", 0, false).error);
        assertEquals(SetupForm.HEIGHT_WEIGHT_MESSAGE, SetupForm.check(ID, "1234", "-170", "60", 0, false).error);
        assertEquals(SetupForm.HEIGHT_WEIGHT_MESSAGE, SetupForm.check(ID, "1234", ".", "60", 0, false).error);
        assertEquals(SetupForm.HEIGHT_WEIGHT_MESSAGE, SetupForm.check(ID, "1234", null, null, 1, true).error);
    }

    @Test public void thenStylesThenPermissions() {
        assertEquals(SetupForm.STYLE_MESSAGE, SetupForm.check(ID, "1234", "170", "60", 0, false).error);
        assertEquals(SetupForm.PERMISSION_MESSAGE, SetupForm.check(ID, "1234", "170", "60", 3, false).error);
    }
}
