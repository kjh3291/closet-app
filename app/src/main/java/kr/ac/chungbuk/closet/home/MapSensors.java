package kr.ac.chungbuk.closet.home;

import kr.ac.chungbuk.closet.ui.Json;
import kr.ac.chungbuk.closet.ui.KoreanTime;

import org.json.JSONArray;
import org.json.JSONObject;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** The markers of an A5 response, shared by the map tab and the 자주 가는 곳 map. */
public final class MapSensors {
    private MapSensors() {}

    /**
     * Every sensor with a position. The state is judged as of {@code now} ({@link SensorState#at}). With
     * {@code dropTestSensors} the test sensors ({@link PersonalPlaces#isTestSensor}) are left out: the
     * 자주 가는 곳 map hides them, the map tab still shows them.
     */
    public static List<SensorMapView.Sensor> parse(JSONObject map, Instant now, boolean dropTestSensors) {
        List<SensorMapView.Sensor> sensors = new ArrayList<>();
        JSONArray values = Json.array(map, "sensors");
        for (int i = 0; i < values.length(); i++) {
            JSONObject sensor = values.optJSONObject(i);
            Double lat = Json.num(sensor, "lat");
            Double lng = Json.num(sensor, "lng");
            if (sensor == null || lat == null || lng == null) {
                continue;
            }
            String id = sensor.optString("id");
            if (dropTestSensors && PersonalPlaces.isTestSensor(id)) {
                continue;
            }
            String name = Json.str(sensor, "name");
            String measuredAt = Json.str(sensor, "measured_at");
            // A kept or unrefreshed map may still say FRESH an hour later; judge it as of now.
            String state = SensorState.at(sensor.optString("state", SensorState.NO_DATA),
                    KoreanTime.parse(measuredAt), now);
            sensors.add(new SensorMapView.Sensor(id, name == null ? id : name,
                    lat, lng, Json.num(sensor, "temperature_c"), state, measuredAt));
        }
        return sensors;
    }
}
