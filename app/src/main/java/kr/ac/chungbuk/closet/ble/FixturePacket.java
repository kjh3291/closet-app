package kr.ac.chungbuk.closet.ble;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.time.Instant;

public final class FixturePacket {
    private FixturePacket() {}

    // Local test convention only: u8 sensor number, s16 centi-degrees, u16 eCO2, s64 epoch seconds.
    public static SensorPacket decode(byte[] bytes, int rssi) {
        if (bytes == null || bytes.length != 13) {
            throw new IllegalArgumentException("Expected a 13-byte fixture packet");
        }
        ByteBuffer payload = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
        int number = Byte.toUnsignedInt(payload.get());
        if (number == 0) {
            throw new IllegalArgumentException("Invalid fixture sensor number");
        }
        double temperature = payload.getShort() / 100.0;
        int eco2 = Short.toUnsignedInt(payload.getShort());
        try {
            return new SensorPacket("S" + number, "테스트 센서 " + number, temperature, eco2,
                    Instant.ofEpochSecond(payload.getLong()), rssi);
        } catch (java.time.DateTimeException e) {
            throw new IllegalArgumentException("Invalid fixture timestamp", e);
        }
    }
}
