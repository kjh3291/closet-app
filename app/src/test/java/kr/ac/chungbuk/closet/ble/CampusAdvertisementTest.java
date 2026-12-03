package kr.ac.chungbuk.closet.ble;

import org.junit.Test;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.time.Instant;
import java.util.Arrays;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class CampusAdvertisementTest {
    private static final String ADDRESS = "01:23:45:67:89:AB";

    @Test public void decodesRegularSensorCo2BeforeSignedTemperature() {
        byte[] data = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN)
                .putShort((short) 42000).putShort((short) -315).putInt(1796270000).array();
        SensorPacket packet = CampusAdvertisement.decode("sensor 06", data, ADDRESS, -55);
        assertEquals("S6", packet.sensorId);
        assertEquals("sensor 06", packet.labSensorName);
        assertEquals(ADDRESS, packet.sensorAddress);
        assertEquals(-3.15, packet.temperatureC, 0.0);
        assertEquals(42000, packet.eco2Ppm);
        assertEquals(Instant.ofEpochSecond(1796270000L), packet.measuredAt);
        assertEquals(-55, packet.rssi);
    }

    @Test public void mapsAllCourseSensorsAndIgnoresBytesAfterThirteen() {
        String[] ids = {"S7", "S15", "S31", "S32", "S33"};
        String[] names = {"sensor 07", "sensor 15", "sensor 31", "sensor 32", "sensor 33"};
        for (int i = 0; i < ids.length; i++) {
            SensorPacket packet = CampusAdvertisement.decode("opensrc" + (i + 1), coursePacket(), ADDRESS, -60);
            assertEquals(ids[i], packet.sensorId);
            assertEquals(names[i], packet.labSensorName);
            assertEquals(-2.01, packet.temperatureC, 0.0);
            assertEquals(612, packet.eco2Ppm);
            assertEquals(Instant.ofEpochSecond(0xffffffffL), packet.measuredAt);
        }
    }

    @Test public void ignoresPacketsWithInvalidNameOrLength() {
        assertNull(CampusAdvertisement.decode(null, new byte[8], ADDRESS, -60));
        assertNull(CampusAdvertisement.decode("sensor 12", null, ADDRESS, -60));
        assertNull(CampusAdvertisement.decode("sensor 00", new byte[8], ADDRESS, -60));
        assertNull(CampusAdvertisement.decode("sensor 35", new byte[8], ADDRESS, -60));
        assertNull(CampusAdvertisement.decode("sensor 15", new byte[8], ADDRESS, -60));
        assertNull(CampusAdvertisement.decode("sensor 12", coursePacket(), ADDRESS, -60));
        assertNull(CampusAdvertisement.decode("opensrc2", Arrays.copyOf(coursePacket(), 12), ADDRESS, -60));
        assertNull(CampusAdvertisement.decode("opensrc6", coursePacket(), ADDRESS, -60));
    }

    private static byte[] coursePacket() {
        return ByteBuffer.allocate(15).order(ByteOrder.LITTLE_ENDIAN)
                .putShort((short) -201).putShort((short) 5000).put((byte) 3)
                .putShort((short) 100).putShort((short) 612).putInt(-1).putShort((short) 3).array();
    }
}
