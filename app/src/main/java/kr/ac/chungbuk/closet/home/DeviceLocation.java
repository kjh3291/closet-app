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

    @SuppressLint("MissingPermission")
    @SuppressWarnings("deprecation")
    private static void requestSingle(LocationManager manager, String provider, LocationListener listener) {
        manager.requestSingleUpdate(provider, listener, Looper.getMainLooper());
    }
}
