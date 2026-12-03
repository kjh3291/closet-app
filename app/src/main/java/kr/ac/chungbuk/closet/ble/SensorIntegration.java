package kr.ac.chungbuk.closet.ble;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.ParcelUuid;

import java.io.IOException;
import java.util.UUID;

import kr.ac.chungbuk.closet.BuildConfig;

public final class SensorIntegration {
    private static final ParcelUuid ENVIRONMENTAL_SENSING =
            ParcelUuid.fromString("0000181a-0000-1000-8000-00805f9b34fb");

    public static final BleScanner.Decoder DECODER = (record, address, rssi) ->
            CampusAdvertisement.decode(record.getDeviceName(), record.getServiceData(ENVIRONMENTAL_SENSING),
                    address, rssi);

    public static LabUpload.Transport labTransport(Context context) {
        // A local mock or an unconfigured app must not write to the shared lab server.
        if (!BuildConfig.API_URL.startsWith("https://")) {
            return null;
        }
        SharedPreferences storage = context.getSharedPreferences("closet-lab", Context.MODE_PRIVATE);
        return (packet, timeout) -> LabSensorTransport.send(
                LabSensorTransport.ENDPOINT, packet, senderId(storage), timeout);
    }

    private static synchronized String senderId(SharedPreferences storage) throws IOException {
        String sender = storage.getString("sender_uuid", "");
        if (sender.isEmpty()) {
            sender = UUID.randomUUID().toString();
            if (!storage.edit().putString("sender_uuid", sender).commit()) {
                throw new IOException("Could not persist the lab sender ID");
            }
        }
        return sender;
    }

    private SensorIntegration() {}
}
