package kr.ac.chungbuk.closet.home;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class NearbySensorsTest {
    @Test public void measuresShortCampusDistances() {
        // 0.001 degree of latitude is about 111 m.
        assertEquals(111.2, NearbySensors.distanceM(36.6283, 127.4562, 36.6293, 127.4562), 0.5);
        assertEquals(0, NearbySensors.distanceM(36.6283, 127.4562, 36.6283, 127.4562), 1e-9);
    }

    @Test public void picksTheClosestSensor() {
        double[][] sensors = {{36.6400, 127.4562}, {36.6288, 127.4562}, {36.6200, 127.4600}};
        double nearest = NearbySensors.nearestM(36.6283, 127.4562, sensors);
        assertEquals(55.6, nearest, 0.5);
        assertTrue(NearbySensors.isNearby(nearest));
    }

    @Test public void hidesWhenNoSensorIsInRange() {
        assertFalse(NearbySensors.isNearby(NearbySensors.nearestM(36.6283, 127.4562, new double[0][])));
        assertFalse(NearbySensors.isNearby(
                NearbySensors.nearestM(36.6283, 127.4562, new double[][]{{36.6320, 127.4562}})));
    }
}
