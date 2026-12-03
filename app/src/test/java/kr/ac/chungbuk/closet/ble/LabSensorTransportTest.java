package kr.ac.chungbuk.closet.ble;

import org.junit.Test;

import java.net.URL;
import java.time.Instant;

import static org.junit.Assert.assertEquals;

public class LabSensorTransportTest {
    @Test public void writesLabSensorNameAndEncodedMobileQuery() throws Exception {
        SensorPacket packet = new SensorPacket("S15", null, -2.01, 612,
                Instant.ofEpochSecond(1796270000L), -60, "sensor 15", "01:23:45:67:89:AB");
        URL url = LabSensorTransport.requestUrl("http://localhost:8080/sensor/sensing/", packet,
                "d8c90c4e-da12-445e-9af2-816f24f48237");
        assertEquals("/sensor/sensing/", url.getPath());
        assertEquals("mac=01%3A23%3A45%3A67%3A89%3AAB&sensor=sensor+15"
                + "&sender=d8c90c4e-da12-445e-9af2-816f24f48237&mode=mobile"
                + "&temp=-2.01&co2=612&time=1796270000&rssi=-60", url.getQuery());
    }
}
