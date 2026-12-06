package kr.ac.chungbuk.closet.reward;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class PointsTextTest {
    @Test public void capNoteFollowsTheServerDailyCap() {
        assertEquals("같은 센서는 1시간에 한 번, 하루 최대 300P까지 받을 수 있어요.", PointsActivity.capNote(300));
        assertEquals("같은 센서는 1시간에 한 번, 하루 최대 1,000P까지 받을 수 있어요.", PointsActivity.capNote(1000));
    }
}
