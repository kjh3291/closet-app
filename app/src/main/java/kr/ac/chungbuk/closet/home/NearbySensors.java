package kr.ac.chungbuk.closet.home;

/**
 * Decides whether a sensor is close enough to show the collect button. Uses the A5 sensor coordinates and
 * the device location; BLE collection itself still checks -80dBm in U4.
 */
public final class NearbySensors {
    /** GPS error plus BLE range. Change after field tests with the real sensors. */
    public static final double RADIUS_M = 150;

    private NearbySensors() {}

    /** Great-circle distance in meters (haversine, same formula as the server's distanceM). */
    public static double distanceM(double lat1, double lng1, double lat2, double lng2) {
        double r = 6_371_000;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double a = Math.pow(Math.sin(dLat / 2), 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) * Math.pow(Math.sin(dLng / 2), 2);
        return 2 * r * Math.asin(Math.min(1, Math.sqrt(a)));
    }

    /** Distance to the closest sensor, or +Infinity with no sensors. sensors[i] = {lat, lng}. */
    public static double nearestM(double lat, double lng, double[][] sensors) {
        double best = Double.POSITIVE_INFINITY;
        for (double[] sensor : sensors) {
            best = Math.min(best, distanceM(lat, lng, sensor[0], sensor[1]));
        }
        return best;
    }

    public static boolean isNearby(double nearestM) {
        return nearestM <= RADIUS_M;
    }
}
