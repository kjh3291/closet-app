package kr.ac.chungbuk.closet.home;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import kr.ac.chungbuk.closet.ui.ErrorText;

import org.junit.Test;

public class RequestAndFeedbackTextTest {
    @Test
    public void quotaNoticeHiddenWhileRequestsRemain() {
        assertNull(RequestActivity.quotaNotice(true, 2));
        assertNull(RequestActivity.quotaNotice(true, 1));
    }

    @Test
    public void quotaNoticeExplainsWhenWeeklyLimitIsUsedUp() {
        assertEquals(ErrorText.forCode("REQUEST_LIMIT_EXCEEDED"), RequestActivity.quotaNotice(true, 0));
    }

    @Test
    public void quotaNoticeExplainsDisabledRequestFirst() {
        assertEquals(ErrorText.forCode("REQUEST_DISABLED"), RequestActivity.quotaNotice(false, 0));
        assertEquals(ErrorText.forCode("REQUEST_DISABLED"), RequestActivity.quotaNotice(false, 2));
    }

    @Test
    public void feedbackConfirmNamesTheChosenFeeling() {
        assertEquals("'추웠어요'로 보낼까요?", HomeActivity.feedbackConfirmTitle("추웠어요"));
    }
}
