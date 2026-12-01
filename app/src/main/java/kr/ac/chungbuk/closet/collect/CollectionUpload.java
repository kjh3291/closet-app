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
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;

public final class CollectionUpload {
    private static final String PENDING = "pending_collection";
    private final SharedPreferences storage;
    private final ClosetApi api;

    public static final class LegacyPendingException extends IOException {
        private LegacyPendingException() {
            super("Pending collection was created under OpenAPI 0.2.0");
        }
    }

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
        FutureTask<LabUpload.Result> labTask = null;
        if (pending != null) {
            envelope = new JSONObject(pending);
            if (isLegacy(envelope)) {
                throw new LegacyPendingException();
            }
        } else {
            if (sensor == null) {
                return null;
            }
            JSONObject request = new JSONObject()
                    .put("request_id", UUID.randomUUID().toString())
                    .put("sensor_id", sensor.sensorId)
                    .put("temperature_c", BigDecimal.valueOf(sensor.temperatureC)
                            .setScale(2, RoundingMode.HALF_UP))
                    .put("eco2_ppm", sensor.eco2Ppm)
                    .put("measured_at", sensor.measuredAt.toString())
                    .put("rssi", sensor.rssi);
            LabUpload.Status initialStatus = lab == null
                    ? LabUpload.Status.UNCONFIGURED : LabUpload.Status.UNKNOWN;
            envelope = new JSONObject()
                    .put("request", request.toString())
                    .put("lab_status", initialStatus.name())
                    .put("lab_retries", 0);
            savePending(envelope);
            if (lab != null) {
                labTask = startLabUpload(lab, sensor);
            }
        }

        try {
            JSONObject response;
            try {
                response = api.createCollection(token, envelope.getString("request"));
            } finally {
                if (labTask != null) {
                    saveLabResult(envelope, labTask);
                }
            }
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

    public void discardLegacyPending() throws IOException, JSONException {
        String pending = storage.getString(PENDING, null);
        if (pending != null && isLegacy(new JSONObject(pending))) {
            clearPending();
        }
    }

    private static boolean isLegacy(JSONObject envelope) throws JSONException {
        return new JSONObject(envelope.getString("request")).has("lab_sent");
    }

    private static FutureTask<LabUpload.Result> startLabUpload(
            LabUpload.Transport lab, SensorPacket sensor) {
        FutureTask<LabUpload.Result> task = new FutureTask<>(() -> LabUpload.send(lab, sensor));
        Thread worker = new Thread(task, "closet-collection-lab");
        worker.setDaemon(true);
        worker.start();
        return task;
    }

    private void saveLabResult(JSONObject envelope, FutureTask<LabUpload.Result> task)
            throws InterruptedException, IOException, JSONException {
        try {
            LabUpload.Result result = task.get();
            envelope.put("lab_status", result.status.name());
            envelope.put("lab_retries", result.retries);
            savePending(envelope);
        } catch (ExecutionException e) {
            // The persisted UNKNOWN status records a lab outcome that could not be confirmed.
        } catch (InterruptedException e) {
            task.cancel(true);
            throw e;
        }
    }

    private void savePending(JSONObject envelope) throws IOException {
        if (!storage.edit().putString(PENDING, envelope.toString()).commit()) {
            throw new IOException("Could not persist the collection request");
        }
    }

    private void clearPending() throws IOException {
        if (!storage.edit().remove(PENDING).commit()) {
            throw new IOException("Could not clear the collection request");
        }
    }
}
