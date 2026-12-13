package kr.ac.chungbuk.closet.home;

import kr.ac.chungbuk.closet.ui.Format;
import kr.ac.chungbuk.closet.ui.Json;
import kr.ac.chungbuk.closet.ui.KoreanTime;

import org.json.JSONArray;
import org.json.JSONObject;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * The home line under the date that says where the sensor reading comes from (A4 {@code source}), and the
 * per-sensor rows behind it for a 자주 가는 곳 (PERSONAL) result. Without {@code weighting} the line is
 * exactly what it was before 자주 가는 곳.
 */
public final class SourceText {
    public static final String NONE = "근처에서 쓸 수 있는 센서 값이 없어요";

    /** One contributor: "4번 74% · 11.0℃" over "이 시간대에 자주 가는 곳 · 3분 전 측정". */
    public static final class Row {
        public final String title;
        public final String detail;

        Row(String title, String detail) {
            this.title = title;
            this.detail = detail;
        }
    }

    private SourceText() {}

    /**
     * @param none     no usable recommendation (type NONE or no feel temperature or band)
     * @param delayed  A5 says the lab sync is late
     */
    public static String line(JSONObject src, boolean none, boolean delayed, Instant now) {
        if (none || src == null) {
            return NONE;
        }
        String type = src.optString("type");
        JSONObject weighting = src.optJSONObject("weighting");
        boolean stale = weighting != null && Json.str(weighting, "fallback") != null;
        StringBuilder line = new StringBuilder();
        if ("PERSONAL".equals(type)) {
            String name = name(src);
            String pct = representativePct(src, weighting);
            if (weighting != null && "HISTORY".equals(Json.str(weighting, "basis"))) {
                line.append("수집 기록으로 찾은 곳 기준 · ").append(name);
            } else {
                line.append("자주 가는 곳 기준 · 지금은 ").append(name);
            }
            if (pct != null) {
                line.append(' ').append(pct).append('%');
            }
        } else if ("NEAREST".equals(type)) {
            String name = Json.str(src, "name");
            if (stale) {
                line.append("자주 가는 곳 값이 오래돼 가까운 센서 기준");
                if (name != null) {
                    line.append(" · ").append(name);
                }
            } else {
                line.append(name == null ? "가까운 센서" : name);
            }
            Double distance = Json.num(src, "distance_m");
            if (distance != null) {
                line.append(" · ").append(Math.round(distance)).append("m");
            }
        } else {
            line.append(stale ? "자주 가는 곳 값이 오래돼 캠퍼스 센서 중앙값" : "캠퍼스 센서 중앙값");
        }
        Instant measured = KoreanTime.parse(Json.str(src, "measured_at"));
        if (measured != null) {
            line.append(" · ").append(KoreanTime.clock(measured));
        }
        if (delayed) {
            line.append(" · 갱신 지연");
        } else if (measured != null) {
            boolean fresh = Duration.between(measured, now).toMinutes() <= 60;
            line.append(fresh ? " · 최신" : " · 오래됨");
        }
        return line.toString();
    }

    /** Title of the rows sheet; null when the line has no rows to open (not a PERSONAL result). */
    public static String sheetTitle(JSONObject src) {
        if (rows(src).isEmpty()) {
            return null;
        }
        JSONObject weighting = src.optJSONObject("weighting");
        return "HISTORY".equals(Json.str(weighting, "basis")) ? "수집 기록으로 찾은 곳 기준" : "자주 가는 곳 기준";
    }

    /** The PERSONAL contributors in the server's order (largest share first); empty otherwise. */
    public static List<Row> rows(JSONObject src) {
        List<Row> rows = new ArrayList<>();
        if (src == null || !"PERSONAL".equals(src.optString("type"))) {
            return rows;
        }
        JSONArray contributors = Json.array(src.optJSONObject("weighting"), "contributors");
        for (int i = 0; i < contributors.length(); i++) {
            JSONObject item = contributors.optJSONObject(i);
            if (item == null) {
                continue;
            }
            StringBuilder title = new StringBuilder(name(item));
            Double pct = Json.num(item, "weight_pct");
            if (pct != null) {
                title.append(' ').append(Math.round(pct)).append('%');
            }
            Double temperature = Json.num(item, "temperature_c");
            if (temperature != null) {
                title.append(" · ").append(Format.temp(temperature));
            }
            StringBuilder detail = new StringBuilder();
            String reason = reason(Json.str(item, "reason"));
            if (reason != null) {
                detail.append(reason);
            }
            Double age = Json.num(item, "age_min");
            if (age != null) {
                if (detail.length() > 0) {
                    detail.append(" · ");
                }
                long minutes = Math.max(0, Math.round(age));
                detail.append(minutes == 0 ? "방금 측정" : minutes + "분 전 측정");
            }
            rows.add(new Row(title.toString(), detail.toString()));
        }
        return rows;
    }

    /** The A4 reason grade in words; null for a grade this app does not know. */
    public static String reason(String code) {
        if (code == null) {
            return null;
        }
        switch (code) {
            case "OFTEN_NOW": return "이 시간대에 자주 가는 곳";
            case "SOMETIMES_NOW": return "이 시간대에 가끔 가는 곳";
            case "OTHER_TIMES": return "다른 시간대에 가는 곳";
            case "SELECTED": return "고른 곳";
            default: return null;
        }
    }

    private static String name(JSONObject object) {
        String name = Json.str(object, "name");
        if (name == null) {
            name = Json.str(object, "sensor_id");
        }
        return name == null ? "센서" : name;
    }

    /** The share of the representative sensor (source.sensor_id), or of the first contributor. */
    private static String representativePct(JSONObject src, JSONObject weighting) {
        JSONArray contributors = Json.array(weighting, "contributors");
        String id = Json.str(src, "sensor_id");
        JSONObject match = null;
        for (int i = 0; i < contributors.length(); i++) {
            JSONObject item = contributors.optJSONObject(i);
            if (item != null && id != null && id.equals(Json.str(item, "sensor_id"))) {
                match = item;
                break;
            }
        }
        if (match == null) {
            match = contributors.optJSONObject(0);
        }
        Double pct = Json.num(match, "weight_pct");
        return pct == null ? null : String.valueOf(Math.round(pct));
    }
}
