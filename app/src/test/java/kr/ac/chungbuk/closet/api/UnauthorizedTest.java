package kr.ac.chungbuk.closet.api;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.net.SocketTimeoutException;

import kr.ac.chungbuk.closet.ui.ErrorText;

/** Only a 401 restarts setup; other failures keep the stored token. */
public class UnauthorizedTest {
    @Test public void onlyA401MeansTheTokenIsGone() {
        assertTrue(ErrorText.isUnauthorized(new ClosetApi.ApiFailure(401, "UNAUTHORIZED")));
        assertTrue(ErrorText.isUnauthorized(new ClosetApi.ApiFailure(401, "")));
        assertFalse(ErrorText.isUnauthorized(new ClosetApi.ApiFailure(403, "FORBIDDEN")));
        assertFalse(ErrorText.isUnauthorized(new ClosetApi.ApiFailure(500, "INTERNAL")));
        assertFalse(ErrorText.isUnauthorized(new ClosetApi.ApiFailure(0, "SERVER_UNCONFIGURED")));
        assertFalse(ErrorText.isUnauthorized(new SocketTimeoutException("Read timed out")));
        assertFalse(ErrorText.isUnauthorized(null));
    }
}
