package kr.ac.chungbuk.closet.ble;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.time.Instant;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class CampusAdvertisement {
    private static final Pattern REGULAR_NAME = Pattern.compile("sensor\\s*([0-9]{1,2})", Pattern.CASE_INSENSITIVE);
    private static final Pattern COURSE_NAME = Pattern.compile("opensrc([1-5])", Pattern.CASE_INSENSITIVE);
    private static final int[] COURSE_NUMBERS = {7, 15, 31, 32, 33};

    private CampusAdvertisement() {}

    static SensorPacket decode(String name, byte[] data, String address, int rssi) {
        if (name == null || data == null) {
            return null;
        }
        String localName = name.trim();
        Matcher course = COURSE_NAME.matcher(localName);
        ByteBuffer packet = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN);
        if (course.matches()) {
            if (data.length < 13) {
                return null;
            }
            int number = COURSE_NUMBERS[Integer.parseInt(course.group(1)) - 1];
            return sensor(number, packet.getShort(0), packet.getShort(7), packet.getInt(9), address, rssi);
        }

        Matcher regular = REGULAR_NAME.matcher(localName);
        if (!regular.matches() || data.length != 8) {
            return null;
        }
        int number = Integer.parseInt(regular.group(1));
        if (number < 1 || number > 34 || isCourseNumber(number)) {
            return null;
        }
        return sensor(number, packet.getShort(2), packet.getShort(0), packet.getInt(4), address, rssi);
    }

    private static boolean isCourseNumber(int number) {
        for (int courseNumber : COURSE_NUMBERS) {
            if (courseNumber == number) {
                return true;
            }
        }
        return false;
    }

    private static SensorPacket sensor(int number, short centiDegrees, short co2, int seconds,
                                       String address, int rssi) {
        String labName = String.format(Locale.ROOT, "sensor %02d", number);
        return new SensorPacket("S" + number, null, centiDegrees / 100.0,
                Short.toUnsignedInt(co2), Instant.ofEpochSecond(Integer.toUnsignedLong(seconds)),
                rssi, labName, address);
    }
}
