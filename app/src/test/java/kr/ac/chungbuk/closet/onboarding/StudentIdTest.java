package kr.ac.chungbuk.closet.onboarding;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class StudentIdTest {
    @Test public void acceptsExactlyTenDigits() {
        assertTrue(StudentId.isValid("2021040030"));
        assertTrue(StudentId.isValid("0000000000"));
    }

    @Test public void rejectsOtherLengthsAndNonDigits() {
        assertFalse(StudentId.isValid(null));
        assertFalse(StudentId.isValid(""));
        assertFalse(StudentId.isValid("202104003"));
        assertFalse(StudentId.isValid("20210400301"));
        assertFalse(StudentId.isValid("202104003a"));
        assertFalse(StudentId.isValid("2021-04003"));
        assertFalse(StudentId.isValid("２０２１０４００３０"));
    }

    @Test public void emptyFieldMeansNoStudentId() {
        assertNull(StudentId.normalize(null));
        assertNull(StudentId.normalize("   "));
        assertEquals("2021040030", StudentId.normalize(" 2021040030 "));
    }

    @Test public void pinIsExactlyFourDigits() {
        assertTrue(StudentId.isValidPin("0123"));
        assertFalse(StudentId.isValidPin(null));
        assertFalse(StudentId.isValidPin(""));
        assertFalse(StudentId.isValidPin("123"));
        assertFalse(StudentId.isValidPin("12345"));
        assertFalse(StudentId.isValidPin("12a4"));
    }

    @Test public void logoutWarnsHarderWithoutAStudentId() {
        assertEquals("학번을 등록하지 않아서 로그아웃하면 이 계정으로 다시 들어올 수 없어요. 로그아웃할까요?",
                StudentId.logoutMessage(null));
        assertEquals("로그아웃할까요? 다시 들어오려면 학번과 PIN이 필요해요.",
                StudentId.logoutMessage("2021040030"));
    }

    @Test public void setupRequiresStudentIdAndPin() {
        assertEquals(StudentId.REQUIRED_MESSAGE, StudentId.saveError(null, "", true));
        assertEquals(StudentId.REQUIRED_MESSAGE, StudentId.saveError(null, null, true));
        assertEquals(StudentId.REQUIRED_MESSAGE, StudentId.saveError("2021040030", "", true));
        assertEquals(StudentId.REQUIRED_MESSAGE, StudentId.saveError(null, "1234", true));
        assertEquals(StudentId.FORMAT_MESSAGE, StudentId.saveError("20210400", "1234", true));
        assertEquals(StudentId.PIN_MESSAGE, StudentId.saveError("2021040030", "12a4", true));
        assertNull(StudentId.saveError("2021040030", "1234", true));
    }

    @Test public void settingsKeepTheRegistrationWhenBothAreEmpty() {
        assertNull(StudentId.saveError(null, "", false));
        assertEquals(StudentId.FORMAT_MESSAGE, StudentId.saveError(null, "1234", false));
        assertEquals(StudentId.PIN_MESSAGE, StudentId.saveError("2021040030", "", false));
        assertNull(StudentId.saveError("2021040030", "1234", false));
    }
}
