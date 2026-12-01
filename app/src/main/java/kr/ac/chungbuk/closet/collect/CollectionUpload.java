package kr.ac.chungbuk.closet.collect;

import android.content.SharedPreferences;

import kr.ac.chungbuk.closet.api.ClosetApi;
import kr.ac.chungbuk.closet.ble.LabUpload;
import kr.ac.chungbuk.closet.ble.SensorPacket;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.UUID;

public final class CollectionUpload {
    private static final String PENDING = "pending_collection";
    private final SharedPreferences storage;
    private final ClosetApi api;

    public CollectionUpload(SharedPreferences storage, ClosetApi api) {
        this.storage = storage;
        this.api = api;
    }

    public boolean hasPending() {
        return storage.contains(PENDING);
    }

    public CollectResult send(String token, SensorPacket sensor, LabUpload.Transport lab)
            throws JSONException, IOException, InterruptedException {
        String pending = storage.getString(PENDING, null);
        JSONObject envelope;
        if (pending != null) {
            envelope = new JSONObject(pending);
        } else {
            if (sensor == null) {
                return null;
            }
            LabUpload.Result labResult = LabUpload.send(lab, sensor);
            JSONObject request = new JSONObject()
                    .put("request_id", UUID.randomUUID().toString())
                    .put("sensor_id", sensor.sensorId)
                    .put("temperature_c", BigDecimal.valueOf(sensor.temperatureC)
                            .setScale(2, RoundingMode.HALF_UP))
                    .put("eco2_ppm", sensor.eco2Ppm)
                    .put("measured_at", sensor.measuredAt.toString())
                    .put("rssi", sensor.rssi)
                    .put("lab_sent", labResult.status == LabUpload.Status.SENT);
            envelope = new JSONObject()
                    .put("request", request.toString())
                    .put("sensor_name", sensor.sensorName)
                    .put("lab_status", labResult.status.name())
                    .put("lab_retries", labResult.retries);
            if (!storage.edit().putString(PENDING, envelope.toString()).commit()) {
                throw new IOException("Could not persist the collection request");
            }
        }
        String request = envelope.getString("request");
        try {
            JSONObject response = api.createCollection(token, request);
            CollectResult result = new CollectResult(envelope, response);
            clearPending();
            return result;
        } catch (ClosetApi.ApiFailure e) {
            if (!e.retryable() && e.status != 401) {
                clearPending();
            }
            throw e;
        }
    }

    private void clearPending() throws IOException {
        if (!storage.edit().remove(PENDING).commit()) {
            throw new IOException("Could not clear the collection request");
        }
    }
}
