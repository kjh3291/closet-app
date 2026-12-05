package kr.ac.chungbuk.closet.ble;

import org.junit.Test;

import java.time.Instant;
import java.util.Arrays;
import java.util.Collections;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;

public class PacketSelectionTest {
    private static final Instant NOW = Instant.parse("2026-12-03T00:12:30Z");

    @Test public void fixtureDecodesSignedTemperatureAndUnsignedCo2() {
        byte[] payload = {
                12, (byte) 0xc7, (byte) 0xfe, 0x50, (byte) 0xc3,
                0x00, (byte) 0xf1, 0x53, 0x65, 0x00, 0x00, 0x00, 0x00
        };
        SensorPacket packet = FixturePacket.decode(payload, -67);
        assertEquals("S12", packet.sensorId);
        assertEquals(-3.13, packet.temperatureC, 0.000001);
        assertEquals(50000, packet.eco2Ppm);
        assertEquals(Instant.ofEpochSecond(1700000000L), packet.measuredAt);
        assertEquals(-67, packet.rssi);
    }

    @Test(expected = IllegalArgumentException.class)
    public void truncatedFixtureIsRejected() {
        FixturePacket.decode(new byte[12], -67);
    }

    @Test public void choosesStrongestFreshPacketAtInclusiveLimits() {
        SensorPacket oldest = packet(-80, -600, -30, 400);
        SensorPacket newest = packet(-62, 60, 50, 400);
        SensorPacket stale = packet(-40, -601, 3, 400);
        SensorPacket future = packet(-30, 61, 3, 400);
        assertSame(oldest, PacketSelection.select(Collections.singletonList(oldest), NOW).packet);
        assertSame(newest, PacketSelection.select(Arrays.asList(oldest, newest, stale, future), NOW).packet);
    }

    @Test public void choosesNewerOfEquallyStrongPackets() {
        SensorPacket older = packet(-70, -30, 10, 400);
        SensorPacket newer = packet(-70, -20, 11, 400);
        assertSame(newer, PacketSelection.select(Arrays.asList(older, newer), NOW).packet);
    }

    @Test public void selectedSensorWinsOverStrongerNearbySensor() {
        SensorPacket selected = packet(-74, 0, 10, 400);
        SensorPacket nearby = new SensorPacket("S15", null, 11, 400, NOW, -42);
        assertSame(selected, PacketSelection.select(Arrays.asList(nearby, selected), NOW, "S12").packet);
        assertSame(nearby, PacketSelection.select(Arrays.asList(nearby, selected), NOW).packet);
    }

    @Test public void unavailableSelectedSensorDoesNotFallBackToAnotherSensor() {
        SensorPacket nearby = new SensorPacket("S15", null, 11, 400, NOW, -42);
        assertEquals(PacketSelection.Error.NO_SENSOR,
                PacketSelection.select(Collections.singletonList(nearby), NOW, "S12").error);
        assertEquals(PacketSelection.Error.WEAK_SIGNAL, PacketSelection.select(
                Arrays.asList(nearby, packet(-81, 0, 10, 400)), NOW, "S12").error);
        assertEquals(PacketSelection.Error.STALE_PACKET, PacketSelection.select(
                Arrays.asList(nearby, packet(-50, -601, 10, 400)), NOW, "S12").error);
    }

    @Test public void reportsInvalidCandidates() {
        assertEquals(PacketSelection.Error.NO_SENSOR,
                PacketSelection.select(Collections.emptyList(), NOW).error);
        assertError(PacketSelection.Error.WEAK_SIGNAL, packet(-81, 0, 10, 400));
        assertError(PacketSelection.Error.STALE_PACKET, packet(-55, -601, 10, 400));
        assertError(PacketSelection.Error.OUT_OF_RANGE, packet(-55, 0, 50.01, 400));
        assertError(PacketSelection.Error.SENSOR_READ_FAIL, packet(-55, 0, 0, 0));
    }

    private static void assertError(PacketSelection.Error expected, SensorPacket input) {
        assertEquals(expected, PacketSelection.select(Collections.singletonList(input), NOW).error);
    }

    private static SensorPacket packet(int rssi, long offset, double temperature, int eco2) {
        return new SensorPacket("S12", null, temperature, eco2, NOW.plusSeconds(offset), rssi);
    }
}
