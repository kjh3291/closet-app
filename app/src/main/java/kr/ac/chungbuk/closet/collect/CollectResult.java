package kr.ac.chungbuk.closet.collect;

import kr.ac.chungbuk.closet.ble.LabUpload;

import org.json.JSONException;
import org.json.JSONObject;

import java.time.Instant;

public final class CollectResult {
    public final String sensorId;
    public final String sensorName;
    public final double temperatureC;
    public final int eco2Ppm;
    public final Instant measuredAt;
    public final int rssi;
    public final LabUpload.Status labStatus;
    public final int labRetries;
    private final String serverResponse;

    CollectResult(JSONObject envelope, JSONObject response) throws JSONException {
        JSONObject request = new JSONObject(envelope.getString("request"));
        sensorId = request.getString("sensor_id");
        sensorName = envelope.optString("sensor_name", sensorId);
        temperatureC = request.getDouble("temperature_c");
        eco2Ppm = request.getInt("eco2_ppm");
        measuredAt = Instant.parse(request.getString("measured_at"));
        rssi = request.getInt("rssi");
        labStatus = LabUpload.Status.valueOf(envelope.getString("lab_status"));
        labRetries = envelope.getInt("lab_retries");
        response.getString("collection_id");
        response.getInt("points_earned");
        serverResponse = response.toString();
    }

    public JSONObject serverResponse() throws JSONException {
        return new JSONObject(serverResponse);
    }
}
