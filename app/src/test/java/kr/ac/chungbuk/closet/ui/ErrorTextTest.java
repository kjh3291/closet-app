package kr.ac.chungbuk.closet.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;

import org.junit.Test;

public class ErrorTextTest {
    private static final String[] SERVER_CODES = {
            "INVALID_FIELD", "OUT_OF_RANGE", "STALE_PACKET", "UNAUTHORIZED", "FORBIDDEN", "UNKNOWN_SENSOR",
            "NOT_FOUND", "REQUEST_ID_CONFLICT", "FEEDBACK_ALREADY_DONE", "INSUFFICIENT_POINTS", "OUT_OF_STOCK",
            "REQUEST_LIMIT_EXCEEDED", "REQUEST_DISABLED", "REQUEST_ALREADY_REVIEWED", "SENSOR_READ_FAIL",
            "WEAK_SIGNAL", "INTERNAL", "STUDENT_ID_TAKEN", "LOGIN_LOCKED",
    };

    @Test public void everyOpenApiErrorCodeHasItsOwnMessage() {
        for (String code : SERVER_CODES) {
            assertNotEquals(code, ErrorText.UNKNOWN, ErrorText.forCode(code));
        }
    }

    @Test public void matchesServerDefaultMessages() {
        assertEquals("오늘은 이미 피드백을 보냈어요", ErrorText.forCode("FEEDBACK_ALREADY_DONE"));
        assertEquals("포인트가 부족해요", ErrorText.forCode("INSUFFICIENT_POINTS"));
        assertEquals("지금은 교환할 수 없는 품목이에요", ErrorText.forCode("OUT_OF_STOCK"));
        assertEquals("자주 바꾸면 추천이 오히려 정확해지지 않아요. 이번 주는 여기까지 반영했어요, 다음 주 월요일에 다시 알려 주세요",
                ErrorText.forCode("REQUEST_LIMIT_EXCEEDED"));
        assertEquals("지금은 받지 않는 요청이에요", ErrorText.forCode("REQUEST_DISABLED"));
        assertEquals("권한이 없습니다", ErrorText.forCode("FORBIDDEN"));
        assertEquals("찾을 수 없습니다", ErrorText.forCode("NOT_FOUND"));
        assertEquals("다시 시작해 주세요", ErrorText.forCode("UNAUTHORIZED"));
    }

    @Test public void unknownOrMissingCodesUseTheGenericMessage() {
        assertEquals(ErrorText.UNKNOWN, ErrorText.forCode(""));
        assertEquals(ErrorText.UNKNOWN, ErrorText.forCode(null));
        assertEquals(ErrorText.UNKNOWN, ErrorText.forCode("SOMETHING_NEW"));
        assertEquals(ErrorText.NETWORK, ErrorText.forError(new java.io.IOException("offline")));
    }

    @Test public void timeoutsMatchTheCollectScreenAndKeepTheRequestForRetry() {
        java.net.SocketTimeoutException timeout = new java.net.SocketTimeoutException("Read timed out");
        assertEquals("서버 응답이 늦어지고 있어요. 잠시 후 다시 시도해 주세요.", ErrorText.forError(timeout));
        org.junit.Assert.assertTrue(ErrorText.keepForRetry(timeout));
    }
}
