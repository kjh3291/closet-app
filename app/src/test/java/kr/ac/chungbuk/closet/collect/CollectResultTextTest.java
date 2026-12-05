package kr.ac.chungbuk.closet.collect;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class CollectResultTextTest {
    @Test public void explainsZeroPointCollections() {
        assertEquals("같은 센서는 1시간 뒤에 다시 포인트를 받아요",
                CollectResultActivity.zeroPointReason("SAME_SENSOR_WITHIN_HOUR", 300));
        assertEquals("오늘 받을 수 있는 300P를 다 채웠어요", CollectResultActivity.zeroPointReason("DAILY_CAP", 300));
        // The cap comes from the server response, not a fixed 300P.
        assertEquals("오늘 받을 수 있는 500P를 다 채웠어요", CollectResultActivity.zeroPointReason("DAILY_CAP", 500));
    }

    @Test public void showsLabStatus() {
        assertEquals("연구실 전송 완료", CollectResultActivity.labMessage("SENT", 0, "?"));
        assertEquals("연구실 전송 실패 (재시도 3회)", CollectResultActivity.labMessage("FAILED", 3, "?"));
        assertEquals("연구실 전송 설정 대기", CollectResultActivity.labMessage("UNCONFIGURED", 0, "?"));
        assertEquals("?", CollectResultActivity.labMessage("UNKNOWN", 0, "?"));
        assertEquals("?", CollectResultActivity.labMessage(null, 0, "?"));
    }

    @Test public void wordsSignalAndAir() {
        assertEquals("강함", CollectResultActivity.signalLabel(-60));
        assertEquals("보통", CollectResultActivity.signalLabel(-70));
        assertEquals("약함", CollectResultActivity.signalLabel(-79));
        assertEquals("좋음", CollectResultActivity.airLabel(612));
        assertEquals("보통", CollectResultActivity.airLabel(1000));
        assertEquals("환기 필요", CollectResultActivity.airLabel(1400));
        assertEquals("나쁨", CollectResultActivity.airLabel(2500));
    }
}
