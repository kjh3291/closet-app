package kr.ac.chungbuk.closet.ui;

import org.json.JSONArray;
import org.json.JSONObject;

/** Null-safe reads for nullable API fields (optString turns JSON null into "null"). */
public final class Json {
    private Json() {}

    public static String str(JSONObject object, String key) {
        if (object == null || !object.has(key) || object.isNull(key)) {
            return null;
        }
        return object.optString(key, null);
    }

    public static Double num(JSONObject object, String key) {
        if (object == null || !object.has(key) || object.isNull(key)) {
            return null;
        }
        double value = object.optDouble(key);
        return Double.isNaN(value) ? null : value;
    }

    public static JSONArray array(JSONObject object, String key) {
        JSONArray array = object == null ? null : object.optJSONArray(key);
        return array == null ? new JSONArray() : array;
    }
}
