package kr.ac.chungbuk.closet.home;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

/** Device location through LocationManager only (no Play services). Needs precise location permission. */
public final class DeviceLocation {
    private static final long FRESH_MS = 10 * 60 * 1000L;
    private static final long TIMEOUT_MS = 10_000L;

    public interface Callback {
        void onResult(Location location);
    }

    private DeviceLocation() {}

    public static boolean hasPrecisePermission(Context context) {
        return context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }

    public static boolean servicesOn(Context context) {
        LocationManager manager = context.getSystemService(LocationManager.class);
        if (manager == null) {
            return false;
        }
        if (Build.VERSION.SDK_INT >= 28) {
            return manager.isLocationEnabled();
        }
        return manager.isProviderEnabled(LocationManager.GPS_PROVIDER)
                || manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER);
    }

    /** Freshest location from the last 10 minutes, or null. */
    @SuppressLint("MissingPermission") // checked by hasPrecisePermission
    public static Location lastKnown(Context context) {
        LocationManager manager = context.getSystemService(LocationManager.class);
        if (manager == null || !hasPrecisePermission(context)) {
            return null;
        }
        Location best = null;
        for (String provider : manager.getProviders(true)) {
            try {
                Location location = manager.getLastKnownLocation(provider);
                if (location != null && System.currentTimeMillis() - location.getTime() <= FRESH_MS
                        && (best == null || location.getTime() > best.getTime())) {
                    best = location;
                }
            } catch (IllegalArgumentException | SecurityException ignored) {
                // Provider disappeared or permission changed; try the next one.
            }
        }
        return best;
    }

    /** One current fix, or null after 10 seconds. The callback runs once on the main thread. */
    @SuppressLint("MissingPermission") // checked by hasPrecisePermission
    public static void requestCurrent(Activity activity, Callback callback) {
        LocationManager manager = activity.getSystemService(LocationManager.class);
        if (manager == null || !hasPrecisePermission(activity) || !servicesOn(activity)) {
            callback.onResult(null);
            return;
        }
        String provider = manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
                ? LocationManager.NETWORK_PROVIDER
                : manager.isProviderEnabled(LocationManager.GPS_PROVIDER) ? LocationManager.GPS_PROVIDER : null;
        if (provider == null) {
            callback.onResult(null);
            return;
        }
        Handler main = new Handler(Looper.getMainLooper());
        boolean[] done = {false};
        LocationListener[] legacy = {null};
        Callback once = location -> {
            if (done[0]) {
                return;
            }
            done[0] = true;
            main.removeCallbacksAndMessages(null);
            if (legacy[0] != null) {
                manager.removeUpdates(legacy[0]);
            }
            if (!activity.isFinishing() && !activity.isDestroyed()) {
                callback.onResult(location);
            }
        };
        main.postDelayed(() -> once.onResult(null), TIMEOUT_MS);
        try {
            if (Build.VERSION.SDK_INT >= 30) {
                manager.getCurrentLocation(provider, null, activity.getMainExecutor(), once::onResult);
            } else {
                legacy[0] = new LocationListener() {
                    @Override public void onLocationChanged(Location location) {
                        once.onResult(location);
                    }

                    @Override public void onStatusChanged(String name, int status, Bundle extras) { }

                    @Override public void onProviderEnabled(String name) { }

                    @Override public void onProviderDisabled(String name) {
                        once.onResult(null);
                    }
                };
                requestSingle(manager, provider, legacy[0]);
            }
        } catch (IllegalArgumentException | SecurityException e) {
            once.onResult(null);
        }
    }

    /** Stops a {@link #watch}. Safe to call more than once. */
    public interface Watch {
        void stop();
    }

    /** Fixes at most this often while watching, and only after the phone moved this far. */
    static final long WATCH_INTERVAL_MS = 5_000L;
    static final float WATCH_DISTANCE_M = 15f;
    /**
     * A fix this much newer replaces the current one even when it is less accurate: GPS stops sending
     * indoors or when standing still (WATCH_DISTANCE_M), and network fixes jump around by more than that.
     */
    static final long NEWER_MS = 2 * 60_000L;

    /**
     * Follows the location from GPS and the network until stopped, on the main thread. GPS and network
     * fixes arrive mixed; the callback gets only those that {@link #replaces} the last one it got, so a
     * rough network fix does not pull a precise GPS fix away. Returns a no-op watch when location is off.
     */
    @SuppressLint("MissingPermission") // checked by hasPrecisePermission
    public static Watch watch(Activity activity, Callback callback) {
        LocationManager manager = activity.getSystemService(LocationManager.class);
        if (manager == null || !hasPrecisePermission(activity) || !servicesOn(activity)) {
            return () -> { };
        }
        Location[] last = {null};
        // All four methods: before API 30 they have no default bodies, and the system calls them.
        LocationListener listener = new LocationListener() {
            @Override public void onLocationChanged(Location location) {
                Location current = last[0];
                if (location != null && (current == null || replaces(location.getTime(),
                        location.hasAccuracy() ? location.getAccuracy() : Float.MAX_VALUE,
                        current.getTime(), current.hasAccuracy() ? current.getAccuracy() : Float.MAX_VALUE))) {
                    last[0] = location;
                    callback.onResult(location);
                }
            }

            @Override public void onStatusChanged(String name, int status, Bundle extras) { }

            @Override public void onProviderEnabled(String name) { }

            @Override public void onProviderDisabled(String name) { }
        };
        boolean started = false;
        for (String provider : new String[]{LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER}) {
            try {
                if (manager.isProviderEnabled(provider)) {
                    manager.requestLocationUpdates(provider, WATCH_INTERVAL_MS, WATCH_DISTANCE_M, listener,
                            Looper.getMainLooper());
                    started = true;
                }
            } catch (IllegalArgumentException | SecurityException ignored) {
                // Provider missing on this phone or permission changed; use the other one.
            }
        }
        if (!started) {
            return () -> { };
        }
        return () -> manager.removeUpdates(listener);
    }

    /**
     * Whether a new fix should replace the current one: clearly newer, or about as new and no less
     * accurate. Times in epoch milliseconds, accuracy as a radius in meters (MAX_VALUE when unknown).
     */
    static boolean replaces(long newTime, float newAccuracyM, long currentTime, float currentAccuracyM) {
        if (newTime - currentTime > NEWER_MS) {
            return true;
        }
        if (newTime < currentTime) {
            return false;
        }
        return newAccuracyM <= currentAccuracyM;
    }

    @SuppressLint("MissingPermission")
    @SuppressWarnings("deprecation")
    private static void requestSingle(LocationManager manager, String provider, LocationListener listener) {
        manager.requestSingleUpdate(provider, listener, Looper.getMainLooper());
    }
}
