package kr.ac.chungbuk.closet.home;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.json.JSONObject;
import org.junit.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class PersonalPlacesTest {
    @Test public void testSensorsAreS9WithTwoMoreDigits() {
        assertTrue(PersonalPlaces.isTestSensor("S901"));
        assertTrue(PersonalPlaces.isTestSensor("S999"));
        // S9 is the real sensor 9번.
        assertFalse(PersonalPlaces.isTestSensor("S9"));
        assertFalse(PersonalPlaces.isTestSensor("S90"));
        assertFalse(PersonalPlaces.isTestSensor("S9001"));
        assertFalse(PersonalPlaces.isTestSensor("S4"));
        assertFalse(PersonalPlaces.isTestSensor("S15"));
        assertFalse(PersonalPlaces.isTestSensor("s901"));
        assertFalse(PersonalPlaces.isTestSensor(null));
    }

    private static final String MAP = "{\"synced_at\":\"2026-12-11T09:40:00+09:00\",\"delayed\":false,\"sensors\":["
            + "{\"id\":\"S4\",\"name\":\"4번\",\"lat\":36.63,\"lng\":127.45,\"temperature_c\":11.0,"
            + "\"state\":\"FRESH\",\"measured_at\":\"2026-12-11T09:37:00+09:00\"},"
            + "{\"id\":\"S9\",\"name\":\"9번\",\"lat\":36.631,\"lng\":127.451,\"temperature_c\":9.5,"
            + "\"state\":\"FRESH\",\"measured_at\":\"2026-12-11T09:37:00+09:00\"},"
            + "{\"id\":\"S901\",\"name\":\"시험 센서\",\"lat\":36.632,\"lng\":127.452,\"temperature_c\":20.0,"
            + "\"state\":\"FRESH\",\"measured_at\":\"2026-12-11T09:37:00+09:00\"},"
            + "{\"id\":\"S7\",\"name\":null,\"lat\":36.633,\"lng\":127.453,\"temperature_c\":null,"
            + "\"state\":\"NO_DATA\",\"measured_at\":null},"
            + "{\"id\":\"S21\",\"name\":\"21번\",\"lat\":null,\"lng\":127.454}]}";

    private static List<String> ids(List<SensorMapView.Sensor> sensors) {
        List<String> ids = new ArrayList<>();
        for (SensorMapView.Sensor sensor : sensors) {
            ids.add(sensor.id);
        }
        return ids;
    }

    @Test public void placesMapHidesTestSensorsButTheMapTabKeepsThem() throws Exception {
        Instant now = Instant.parse("2026-12-11T00:40:00Z");
        JSONObject map = new JSONObject(MAP);
        assertEquals(Arrays.asList("S4", "S9", "S7"), ids(MapSensors.parse(map, now, true)));
        assertEquals(Arrays.asList("S4", "S9", "S901", "S7"), ids(MapSensors.parse(map, now, false)));
        // A missing name falls back to the id.
        assertEquals("S7", MapSensors.parse(map, now, true).get(2).name);
    }

    @Test public void preselectKeepsStoredPlacesThatAreOnTheMap() {
        assertEquals(Arrays.asList("S7", "S4"), PersonalPlaces.preselect(
                Arrays.asList("S7", "S15", "S901", "S4"), Arrays.asList("S4", "S7", "S9", "S901")));
        assertEquals(Collections.emptyList(), PersonalPlaces.preselect(null, Arrays.asList("S4")));
        assertEquals(Collections.emptyList(), PersonalPlaces.preselect(Arrays.asList("S4"), Collections.emptyList()));
    }

    @Test public void chosenLineListsNamesInTheChosenOrder() {
        Map<String, String> names = new HashMap<>();
        names.put("S4", "4번");
        names.put("S7", "7번");
        assertEquals("고른 곳: 4번 · 7번", PersonalPlaces.chosenLine(Arrays.asList("S4", "S7"), names));
        assertEquals("고른 곳: 7번 · S15", PersonalPlaces.chosenLine(Arrays.asList("S7", "S15"), names));
        assertEquals("아직 고른 곳이 없어요", PersonalPlaces.chosenLine(Collections.emptyList(), names));
    }

    @Test public void noticeShowsOnceForAccountsSetUpBeforePlaces() {
        // Existing account, server knows places, nothing else to show: once.
        assertTrue(PersonalPlaces.shouldNotify(false, false, true, false));
        assertFalse(PersonalPlaces.shouldNotify(false, true, true, false));
        // Went through step 3 (finished, skipped or not offered): the guide there was enough.
        assertFalse(PersonalPlaces.shouldNotify(true, false, true, false));
        // Rolled-back server: nothing to announce.
        assertFalse(PersonalPlaces.shouldNotify(false, false, false, false));
        // Another notice ("설정을 저장했어요.") is on screen: wait for the next home.
        assertFalse(PersonalPlaces.shouldNotify(false, false, true, true));
    }

    @Test public void doneWithNothingChosenSendsOnlyWhenPlacesWereTakenOff() {
        List<String> none = new ArrayList<>();
        // Nothing before, nothing now: same as [건너뛰기].
        assertFalse(PersonalPlaces.sendsOnDone(none, none));
        assertFalse(PersonalPlaces.sendsOnDone(null, null));
        // Stored places all taken off: A18 with [] clears them.
        assertTrue(PersonalPlaces.sendsOnDone(none, Arrays.asList("S4", "S7")));
        assertTrue(PersonalPlaces.sendsOnDone(Arrays.asList("S4"), none));
        assertTrue(PersonalPlaces.sendsOnDone(Arrays.asList("S4"), Arrays.asList("S4")));
    }

    @Test public void backIsIgnoredOnlyWhileSaving() {
        assertTrue(PersonalPlaces.backAllowed(false));
        assertFalse(PersonalPlaces.backAllowed(true));
    }

    @Test public void storedPlacesNotOnTheMapAreKeptWhenSaving() {
        List<String> onMap = Arrays.asList("S4", "S7", "S21");
        // S12 has no coordinates and S901 is a test sensor: neither was shown, so both stay.
        assertEquals(Arrays.asList("S21", "S12", "S901"), PersonalPlaces.toSend(Arrays.asList("S21"),
                Arrays.asList("S4", "S12", "S901"), onMap));
        // Everything shown was taken off: only the hidden ones remain.
        assertEquals(Arrays.asList("S12"), PersonalPlaces.toSend(new ArrayList<>(),
                Arrays.asList("S4", "S12"), onMap));
        // Cleared with nothing hidden: [] clears on the server.
        assertEquals(Collections.emptyList(), PersonalPlaces.toSend(new ArrayList<>(),
                Arrays.asList("S4", "S7"), onMap));
        // No duplicates, chosen order first.
        assertEquals(Arrays.asList("S7", "S4"), PersonalPlaces.toSend(Arrays.asList("S7", "S4"),
                Arrays.asList("S4", "S7"), onMap));
        assertEquals(Arrays.asList("S4"), PersonalPlaces.toSend(Arrays.asList("S4"), null, onMap));
    }

    @Test public void aChoiceKeptOverARecreationWinsOverThePreselection() {
        List<String> onMap = Arrays.asList("S4", "S7", "S21");
        List<String> preselected = Arrays.asList("S4", "S7");
        // No saved choice: the stored places.
        assertEquals(preselected, PersonalPlaces.firstChoice(null, preselected, onMap));
        // The user had changed it before the recreation.
        assertEquals(Arrays.asList("S21", "S4"), PersonalPlaces.firstChoice(
                new ArrayList<>(Arrays.asList("S21", "S4")), preselected, onMap));
        // Took everything off: stays empty, not the preselection again.
        assertEquals(Collections.emptyList(), PersonalPlaces.firstChoice(new ArrayList<>(), preselected, onMap));
        // A sensor that left the map meanwhile is dropped.
        assertEquals(Arrays.asList("S7"), PersonalPlaces.firstChoice(Arrays.asList("S7", "S30"), preselected, onMap));
    }
}
