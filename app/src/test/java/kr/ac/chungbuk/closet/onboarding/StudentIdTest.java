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
}
