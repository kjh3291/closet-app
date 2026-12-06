package kr.ac.chungbuk.closet.ble;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

public final class PacketSelection {
    public enum Error { NO_SENSOR, WEAK_SIGNAL, STALE_PACKET, SENSOR_READ_FAIL, OUT_OF_RANGE }

    public static final class Result {
        public final SensorPacket packet;
        public final Error error;

        private Result(SensorPacket packet, Error error) {
            this.packet = packet;
            this.error = error;
        }
    }

    public static Result select(List<SensorPacket> packets, Instant now) {
        return select(packets, now, null);
    }

    public static Result select(List<SensorPacket> packets, Instant now, String targetSensorId) {
        List<SensorPacket> strongPackets = new ArrayList<>();
        boolean sawCandidate = false;
        for (SensorPacket packet : packets) {
            if (targetSensorId != null && !targetSensorId.equals(packet.sensorId)) {
                continue;
            }
            sawCandidate = true;
            if (packet.rssi >= -80) {
                strongPackets.add(packet);
            }
        }
        if (strongPackets.isEmpty()) {
            return new Result(null, sawCandidate ? Error.WEAK_SIGNAL : Error.NO_SENSOR);
        }

        Instant oldest = now.minusSeconds(600);
        Instant newest = now.plusSeconds(60);
        SensorPacket best = null;
        Error failure = Error.STALE_PACKET;
        for (SensorPacket packet : strongPackets) {
            if (packet.measuredAt.isBefore(oldest) || packet.measuredAt.isAfter(newest)) {
                continue;
            }
            if (packet.temperatureC == 0 && packet.eco2Ppm == 0) {
                if (failure == Error.STALE_PACKET) {
                    failure = Error.SENSOR_READ_FAIL;
                }
                continue;
            }
            if (packet.temperatureC < -30 || packet.temperatureC > 50) {
                failure = Error.OUT_OF_RANGE;
                continue;
            }
            if (best == null || packet.rssi > best.rssi
                    || (packet.rssi == best.rssi && packet.measuredAt.isAfter(best.measuredAt))) {
                best = packet;
            }
        }
        return best == null ? new Result(null, failure) : new Result(best, null);
    }
}
