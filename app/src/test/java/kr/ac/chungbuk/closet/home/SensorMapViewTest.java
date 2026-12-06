package kr.ac.chungbuk.closet.home;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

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
}
