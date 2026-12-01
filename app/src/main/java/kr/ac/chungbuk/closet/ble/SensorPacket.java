package kr.ac.chungbuk.closet.ble;

import java.time.Instant;

public final class SensorPacket {
    public final String sensorId;
    public final String sensorName;
    public final double temperatureC;
    public final int eco2Ppm;
    public final Instant measuredAt;
    public final int rssi;

    public SensorPacket(String sensorId, String sensorName, double temperatureC, int eco2Ppm,
                        Instant measuredAt, int rssi) {
        if (sensorId == null || sensorId.trim().isEmpty() || measuredAt == null
                || !Double.isFinite(temperatureC) || eco2Ppm < 0 || rssi > 0) {
            throw new IllegalArgumentException("Invalid sensor packet fields");
        }
        this.sensorId = sensorId;
        this.sensorName = sensorName;
        this.temperatureC = temperatureC;
        this.eco2Ppm = eco2Ppm;
        this.measuredAt = measuredAt;
        this.rssi = rssi;
    }
}
