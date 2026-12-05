package kr.ac.chungbuk.closet.ui;

import static org.junit.Assert.assertEquals;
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
}
