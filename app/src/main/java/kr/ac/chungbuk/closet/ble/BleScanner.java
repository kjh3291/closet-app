package kr.ac.chungbuk.closet.ble;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothManager;
import android.bluetooth.le.BluetoothLeScanner;
import android.bluetooth.le.ScanCallback;
import android.bluetooth.le.ScanRecord;
import android.bluetooth.le.ScanResult;
import android.bluetooth.le.ScanSettings;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

public final class BleScanner {
    public static final int SCAN_SECONDS = 10;

    public interface Decoder {
        // Return null for advertisements from unrelated devices.
        SensorPacket decode(ScanRecord record, String address, int rssi);
    }

    public interface Listener {
        void onTick(int secondsRemaining);
        void onComplete(PacketSelection.Result result);
        void onError(String message);
    }

    private final Context context;
    private final Handler main = new Handler(Looper.getMainLooper());
    private BluetoothLeScanner scanner;
    private ScanCallback callback;
    private Runnable timer;

    public BleScanner(Context context) {
        this.context = context;
    }

    public void start(Decoder decoder, String targetSensorId, Listener listener) {
        stop();
        BluetoothManager manager = context.getSystemService(BluetoothManager.class);
        BluetoothAdapter adapter = manager == null ? null : manager.getAdapter();
        if (adapter == null) {
            listener.onError("이 기기는 블루투스 수집을 지원하지 않아요.");
            return;
        }

        try {
            scanner = adapter.isEnabled() ? adapter.getBluetoothLeScanner() : null;
            if (scanner == null) {
                listener.onError("블루투스를 켠 뒤 다시 시도해 주세요.");
                return;
            }
            List<SensorPacket> packets = new ArrayList<>();
            callback = new ScanCallback() {
                @Override public void onScanResult(int type, ScanResult result) {
                    main.post(() -> {
                        if (callback != this || result.getScanRecord() == null) {
                            return;
                        }
                        try {
                            SensorPacket packet = decoder.decode(result.getScanRecord(),
                                    result.getDevice().getAddress(), result.getRssi());
                            if (packet != null) {
                                packets.add(packet);
                            }
                        } catch (SecurityException e) {
                            stop();
                            listener.onError("블루투스와 위치 권한을 허용해 주세요.");
                        } catch (IllegalArgumentException ignored) {
                            // A malformed advertisement must not end the scan.
                        }
                    });
                }

                @Override public void onScanFailed(int code) {
                    main.post(() -> {
                        if (callback == this) {
                            stop();
                            listener.onError("블루투스 스캔을 시작하지 못했어요 (" + code + ").");
                        }
                    });
                }
            };
            long deadline = SystemClock.elapsedRealtime() + SCAN_SECONDS * 1000L;
            scanner.startScan(null, new ScanSettings.Builder()
                    .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build(), callback);
            timer = new Runnable() {
                @Override public void run() {
                    long remaining = deadline - SystemClock.elapsedRealtime();
                    if (remaining <= 0) {
                        stop();
                        listener.onComplete(PacketSelection.select(packets, Instant.now(), targetSensorId));
                        return;
                    }
                    listener.onTick((int) ((remaining + 999) / 1000));
                    main.postDelayed(this, (remaining - 1) % 1000 + 1);
                }
            };
            timer.run();
        } catch (SecurityException e) {
            stop();
            listener.onError("블루투스와 위치 권한을 허용해 주세요.");
        } catch (IllegalStateException e) {
            stop();
            listener.onError("블루투스 상태를 확인한 뒤 다시 시도해 주세요.");
        }
    }

    public void stop() {
        if (timer != null) {
            main.removeCallbacks(timer);
            timer = null;
        }
        ScanCallback previous = callback;
        callback = null;
        if (scanner != null && previous != null) {
            try {
                scanner.stopScan(previous);
            } catch (SecurityException | IllegalStateException ignored) {
                // Bluetooth may have been disabled or its permission revoked during the scan.
            }
        }
        scanner = null;
    }
}
