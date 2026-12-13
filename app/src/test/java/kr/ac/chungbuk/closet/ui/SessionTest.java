package kr.ac.chungbuk.closet.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import kr.ac.chungbuk.closet.collect.CollectionUpload;

import org.junit.Test;

import java.util.Set;

/** A 401 drops everything tied to the old account, but keeps what the user chose on this phone. */
public class SessionTest {
    @Test public void forgettingTheAccountDropsTokenAndEveryPendingRequest() {
        PendingRequestIdTest.FakePrefs prefs = new PendingRequestIdTest.FakePrefs();
        prefs.values.put("token", "old-token");
        prefs.values.put(PendingRequestId.REDEMPTION, "id\nCOUPON");
        prefs.values.put(PendingRequestId.CUSTOM_REQUEST, "id\nCOLD_SENSITIVE");
        prefs.values.put(CollectionUpload.PENDING, "{\"request\":\"{}\"}");
        prefs.values.put("styles", "[\"CASUAL\"]");

        assertTrue(Session.forgetAccount(prefs));

        assertEquals(Set.of("styles"), prefs.values.keySet());
    }

    /** U10 [로그아웃]: nothing of the old account is left, including what a 401 keeps. */
    @Test public void loggingOutClearsEveryAccountKey() {
        PendingRequestIdTest.FakePrefs prefs = new PendingRequestIdTest.FakePrefs();
        prefs.values.put("token", "old-token");
        prefs.values.put("styles", "[\"CASUAL\"]");
        prefs.values.put("bmi_band", "NORMAL");
        prefs.values.put(PendingRequestId.REDEMPTION, "id\nCOUPON");
        prefs.values.put(PendingRequestId.CUSTOM_REQUEST, "id\nCOLD_SENSITIVE");
        prefs.values.put(CollectionUpload.PENDING, "{\"request\":\"{}\"}");
        prefs.values.put("home_feedback_day", "2026-12-06");
        prefs.values.put("home_feedback_feel", "OK");

        assertTrue(Session.clearAccount(prefs));

        assertTrue(prefs.values.isEmpty());
        // A cleared storage opens the setup screen (MainActivity checks "styles") with no token.
        assertFalse(prefs.contains("styles"));
        assertEquals("", prefs.getString("token", ""));
    }

    /** A 학번 login or sign-up keeps only the new token, so step 2 asks for the setup again. */
    @Test public void startingAnAccountKeepsOnlyTheNewToken() {
        PendingRequestIdTest.FakePrefs prefs = new PendingRequestIdTest.FakePrefs();
        prefs.values.put("token", "old-token");
        prefs.values.put("styles", "[\"CASUAL\"]");
        prefs.values.put("bmi_band", "NORMAL");
        prefs.values.put(CollectionUpload.PENDING, "{}");

        assertTrue(Session.startAccount(prefs, "new-token"));

        assertEquals(java.util.Map.of("token", "new-token"), prefs.values);
    }
}
