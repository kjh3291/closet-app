package kr.ac.chungbuk.closet.home;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.json.JSONObject;
import org.junit.Test;

import java.time.Instant;
import java.util.List;

/** The home source line for every A4 source shape of spec v2.1 §4·§5, with the example JSON. */
public class SourceTextTest {
    /** 09:40 KST; the readings below were measured at 09:37 KST. */
    private static final Instant NOW = Instant.parse("2026-12-11T00:40:00Z");
    private static final String MEASURED = "\"measured_at\":\"2026-12-11T09:37:00+09:00\"";

    private static final String CONTRIBUTORS = "\"contributors\":["
            + "{\"sensor_id\":\"S4\",\"name\":\"4번\",\"temperature_c\":11.0,\"weight_pct\":74,\"reason\":\"OFTEN_NOW\",\"age_min\":3},"
            + "{\"sensor_id\":\"S7\",\"name\":\"7번\",\"temperature_c\":9.0,\"weight_pct\":17,\"reason\":\"SOMETIMES_NOW\",\"age_min\":12},"
            + "{\"sensor_id\":\"S21\",\"name\":\"21번\",\"temperature_c\":8.0,\"weight_pct\":9,\"reason\":\"SELECTED\",\"age_min\":0}]";

    private static JSONObject personal(String basis) throws Exception {
        return new JSONObject("{\"type\":\"PERSONAL\",\"sensor_id\":\"S4\",\"name\":\"4번\",\"distance_m\":null,"
                + "\"temperature_c\":10.40," + MEASURED + ",\"source\":\"LAB\",\"weighting\":{\"model\":\"personal-v1\","
                + "\"basis\":\"" + basis + "\",\"fallback\":null,\"selected_count\":3,\"used_count\":3," + CONTRIBUTORS + "}}");
    }

    private static String fallback(String basis, String fallback) {
        return ",\"weighting\":{\"model\":\"personal-v1\",\"basis\":\"" + basis + "\",\"fallback\":\"" + fallback
                + "\",\"selected_count\":3,\"used_count\":0,\"contributors\":[]}";
    }

    private static String line(JSONObject src) {
        return SourceText.line(src, false, false, NOW);
    }

    @Test public void personalFavorites() throws Exception {
        assertEquals("자주 가는 곳 기준 · 지금은 4번 74% · 오전 9:37 · 최신", line(personal("FAVORITES")));
    }

    @Test public void personalHistory() throws Exception {
        assertEquals("수집 기록으로 찾은 곳 기준 · 4번 74% · 오전 9:37 · 최신", line(personal("HISTORY")));
    }

    @Test public void staleFavoritesFallBackToTheNearestSensor() throws Exception {
        JSONObject src = new JSONObject("{\"type\":\"NEAREST\",\"sensor_id\":\"S4\",\"name\":\"4번\",\"distance_m\":20.4,"
                + "\"temperature_c\":9.1," + MEASURED + fallback("FAVORITES", "FAVORITES_STALE") + "}");
        assertEquals("자주 가는 곳 값이 오래돼 가까운 센서 기준 · 4번 · 20m · 오전 9:37 · 최신", line(src));
    }

    @Test public void staleHistoryFallsBackToTheCampusMedian() throws Exception {
        JSONObject src = new JSONObject("{\"type\":\"CAMPUS_MEDIAN\",\"sensor_id\":null,\"name\":null,"
                + "\"distance_m\":null,\"temperature_c\":9.0," + MEASURED + fallback("HISTORY", "HISTORY_STALE") + "}");
        assertEquals("자주 가는 곳 값이 오래돼 캠퍼스 센서 중앙값 · 오전 9:37 · 최신", line(src));
    }

    @Test public void staleFallbackWithNothingLeftKeepsTheNoneText() throws Exception {
        JSONObject src = new JSONObject("{\"type\":\"NONE\",\"sensor_id\":null,\"temperature_c\":null,"
                + "\"measured_at\":null" + fallback("FAVORITES", "FAVORITES_STALE") + "}");
        assertEquals("근처에서 쓸 수 있는 센서 값이 없어요", SourceText.line(src, true, false, NOW));
    }

    @Test public void withoutWeightingTheLineIsExactlyAsBefore() throws Exception {
        JSONObject nearest = new JSONObject("{\"type\":\"NEAREST\",\"sensor_id\":\"S4\",\"name\":\"4번\","
                + "\"distance_m\":20.4,\"temperature_c\":9.1," + MEASURED + "}");
        assertEquals("4번 · 20m · 오전 9:37 · 최신", line(nearest));
        JSONObject unnamed = new JSONObject("{\"type\":\"NEAREST\",\"name\":null,\"distance_m\":null," + MEASURED + "}");
        assertEquals("가까운 센서 · 오전 9:37 · 최신", line(unnamed));
        JSONObject median = new JSONObject("{\"type\":\"CAMPUS_MEDIAN\",\"weighting\":null," + MEASURED + "}");
        assertEquals("캠퍼스 센서 중앙값 · 오전 9:37 · 최신", line(median));
        assertEquals("근처에서 쓸 수 있는 센서 값이 없어요", SourceText.line(null, false, false, NOW));
        assertEquals("근처에서 쓸 수 있는 센서 값이 없어요", SourceText.line(nearest, true, false, NOW));
    }

    @Test public void timeAndFreshnessSuffixWorkAsBefore() throws Exception {
        JSONObject src = personal("FAVORITES");
        assertEquals("자주 가는 곳 기준 · 지금은 4번 74% · 오전 9:37 · 갱신 지연", SourceText.line(src, false, true, NOW));
        Instant later = NOW.plusSeconds(2 * 3600);
        assertEquals("자주 가는 곳 기준 · 지금은 4번 74% · 오전 9:37 · 오래됨", SourceText.line(src, false, false, later));
        JSONObject noTime = new JSONObject("{\"type\":\"NEAREST\",\"name\":\"4번\",\"distance_m\":5}");
        assertEquals("4번 · 5m", line(noTime));
        assertEquals("4번 · 5m · 갱신 지연", SourceText.line(noTime, false, true, NOW));
    }

    @Test public void representativeShareFollowsTheSourceSensor() throws Exception {
        JSONObject src = personal("FAVORITES");
        src.put("sensor_id", "S7").put("name", "7번");
        assertEquals("자주 가는 곳 기준 · 지금은 7번 17% · 오전 9:37 · 최신", line(src));
    }

    @Test public void rowsShowShareReasonAndAge() throws Exception {
        List<SourceText.Row> rows = SourceText.rows(personal("FAVORITES"));
        assertEquals(3, rows.size());
        assertEquals("4번 74% · 11.0℃", rows.get(0).title);
        assertEquals("이 시간대에 자주 가는 곳 · 3분 전 측정", rows.get(0).detail);
        assertEquals("이 시간대에 가끔 가는 곳 · 12분 전 측정", rows.get(1).detail);
        assertEquals("고른 곳 · 방금 측정", rows.get(2).detail);
        assertEquals("자주 가는 곳 기준", SourceText.sheetTitle(personal("FAVORITES")));
        assertEquals("수집 기록으로 찾은 곳 기준", SourceText.sheetTitle(personal("HISTORY")));
    }

    @Test public void reasonsInWords() {
        assertEquals("이 시간대에 자주 가는 곳", SourceText.reason("OFTEN_NOW"));
        assertEquals("이 시간대에 가끔 가는 곳", SourceText.reason("SOMETIMES_NOW"));
        assertEquals("다른 시간대에 가는 곳", SourceText.reason("OTHER_TIMES"));
        assertEquals("고른 곳", SourceText.reason("SELECTED"));
        assertNull(SourceText.reason("SOMETHING_NEW"));
    }

    @Test public void onlyPersonalResultsHaveRows() throws Exception {
        JSONObject nearest = new JSONObject("{\"type\":\"NEAREST\",\"name\":\"4번\"" + fallback("FAVORITES", "FAVORITES_STALE") + "}");
        assertTrue(SourceText.rows(nearest).isEmpty());
        assertNull(SourceText.sheetTitle(nearest));
        assertNull(SourceText.sheetTitle(null));
    }
}
