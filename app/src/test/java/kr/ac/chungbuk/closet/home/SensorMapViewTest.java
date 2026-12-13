package kr.ac.chungbuk.closet.home;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Set;

public class SensorMapViewTest {
    @Test public void keepsTheCenterWhereTheViewStaysOverTheCampus() {
        // Campus 10..20 wide, view half width 2: the center may move between 12 and 18.
        assertEquals(12, SensorMapView.clampBetween(5, 10 + 2, 20 - 2), 1e-9);
        assertEquals(15, SensorMapView.clampBetween(15, 10 + 2, 20 - 2), 1e-9);
        assertEquals(18, SensorMapView.clampBetween(25, 10 + 2, 20 - 2), 1e-9);
    }

    @Test public void keepsAWiderViewAroundTheWholeCampus() {
        // View half width 8 on a campus 10..20: the center may move only while the campus stays in view.
        assertEquals(12, SensorMapView.clampBetween(5, 10 + 8, 20 - 8), 1e-9);
        assertEquals(17, SensorMapView.clampBetween(17, 10 + 8, 20 - 8), 1e-9);
        assertEquals(18, SensorMapView.clampBetween(30, 10 + 8, 20 - 8), 1e-9);
    }

    @Test public void tapChoosesAndTapAgainUnchoosesKeepingTheOrder() {
        Set<String> chosen = new LinkedHashSet<>();
        assertTrue(SensorMapView.toggle(chosen, "S4"));
        assertTrue(SensorMapView.toggle(chosen, "S7"));
        assertTrue(SensorMapView.toggle(chosen, "S21"));
        assertEquals(Arrays.asList("S4", "S7", "S21"), new ArrayList<>(chosen));
        assertFalse(SensorMapView.toggle(chosen, "S7"));
        assertEquals(Arrays.asList("S4", "S21"), new ArrayList<>(chosen));
        // Chosen again: it goes to the end.
        assertTrue(SensorMapView.toggle(chosen, "S7"));
        assertEquals(Arrays.asList("S4", "S21", "S7"), new ArrayList<>(chosen));
    }

    @Test public void toggleIgnoresAChoiceBeyondSixtyFour() {
        Set<String> chosen = new LinkedHashSet<>();
        for (int i = 1; i <= SensorMapView.MAX_CHOSEN; i++) {
            assertTrue(SensorMapView.toggle(chosen, "S" + i));
        }
        assertEquals(64, chosen.size());
        assertFalse(SensorMapView.toggle(chosen, "S65"));
        assertEquals(64, chosen.size());
        assertFalse(chosen.contains("S65"));
        // Un-choosing still works at the cap, and then there is room again.
        assertFalse(SensorMapView.toggle(chosen, "S3"));
        assertTrue(SensorMapView.toggle(chosen, "S65"));
        assertEquals(64, chosen.size());
    }

    @Test public void talkBackReadsChosenMarkers() {
        SensorMapView.Sensor sensor = new SensorMapView.Sensor("S4", "4번", 36.6, 127.4, 11.0,
                SensorState.FRESH, "2026-12-11T09:37:00+09:00");
        assertEquals("4번, 선택됨, 11.0℃, 최신", SensorMapView.markerLabel(sensor, true));
        assertEquals("4번, 11.0℃, 최신", SensorMapView.markerLabel(sensor, false));
        SensorMapView.Sensor empty = new SensorMapView.Sensor("S7", "7번", 36.6, 127.4, null,
                SensorState.NO_DATA, null);
        assertEquals("7번, 선택됨, 기온 값 없음, 값 없음", SensorMapView.markerLabel(empty, true));
    }
}
