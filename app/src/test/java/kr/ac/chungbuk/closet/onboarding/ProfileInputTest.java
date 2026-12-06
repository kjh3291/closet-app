package kr.ac.chungbuk.closet.onboarding;

import org.junit.Test;

import static kr.ac.chungbuk.closet.onboarding.ProfileInput.BmiBand.HEAVY;
import static kr.ac.chungbuk.closet.onboarding.ProfileInput.BmiBand.NORMAL;
import static kr.ac.chungbuk.closet.onboarding.ProfileInput.BmiBand.THIN;
import static org.junit.Assert.assertEquals;

public class ProfileInputTest {
    @Test public void classifiesBmiAtBothThresholds() {
        assertEquals(THIN, ProfileInput.bmiBand(200, 73.99));
        assertEquals(NORMAL, ProfileInput.bmiBand(200, 74));
        assertEquals(NORMAL, ProfileInput.bmiBand(200, 99.99));
        assertEquals(HEAVY, ProfileInput.bmiBand(200, 100));
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsNegativeHeight() {
        ProfileInput.bmiBand(-180, 70);
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsNonFiniteWeight() {
        ProfileInput.bmiBand(180, Double.NaN);
    }
}
