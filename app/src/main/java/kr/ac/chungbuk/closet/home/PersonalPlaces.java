package kr.ac.chungbuk.closet.home;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/** 자주 가는 곳 (A3 favorite_sensor_ids, A18): the rules the screens share, kept free of Android. */
public final class PersonalPlaces {
    /**
     * Test sensors, same pattern as the server (closet-server src/recommend/personal.ts TEST_SENSOR_ID):
     * S901 and the like. S9 is the real sensor 9번 and does not match. They are hidden from the 자주 가는 곳
     * map; the map tab still shows them.
     */
    public static final Pattern TEST_SENSOR = Pattern.compile("^S9[0-9]{2}$");

    /** One-time home notice for accounts set up before 자주 가는 곳 existed. */
    public static final String NOTICE = "이제 수집 기록으로 자주 가는 곳을 찾아 추천해요";
    /** Local key: the notice above was shown on this account. */
    public static final String NOTICE_SHOWN = "personal_notice_shown";
    /** Step 3 guide line. */
    public static final String GUIDE = "고른 곳 기온으로 추천해요. 안 고르면 수집 기록으로 자주 가는 곳을 찾아요";
    /** Home notice when A18 failed during the start (any error, a rolled-back server's 404 included). */
    public static final String LATER = "나중에 설정에서 고를 수 있어요";

    private PersonalPlaces() {}

    public static boolean isTestSensor(String sensorId) {
        return sensorId != null && TEST_SENSOR.matcher(sensorId).matches();
    }

    /**
     * The stored places that are on the map now, in the stored order: A3 lists active sensors only, and a
     * test sensor or one missing from A5 cannot be shown or chosen, so it is not preselected either.
     */
    public static List<String> preselect(List<String> stored, Collection<String> onMap) {
        List<String> kept = new ArrayList<>();
        if (stored == null) {
            return kept;
        }
        Set<String> available = new HashSet<>(onMap);
        for (String id : stored) {
            if (available.contains(id) && !isTestSensor(id) && !kept.contains(id)) {
                kept.add(id);
            }
        }
        return kept;
    }

    /**
     * What the map shows chosen once it arrives: the choice saved before the screen was recreated (dark
     * mode, multi-window, process death) when there is one, even an empty one, else the preselection.
     * A restored id no longer on the map is dropped like a stored one.
     */
    public static List<String> firstChoice(List<String> restored, List<String> preselected,
                                           Collection<String> onMap) {
        if (restored == null) {
            return preselected == null ? new ArrayList<>() : new ArrayList<>(preselected);
        }
        return preselect(restored, onMap);
    }

    /**
     * Whether [완료] of step 3 sends A18. Nothing chosen is the same as [건너뛰기] only when nothing was
     * chosen to begin with: a user who had places and took them all off asks the server to clear them.
     */
    public static boolean sendsOnDone(List<String> chosen, List<String> preselected) {
        return !isEmpty(chosen) || !isEmpty(preselected);
    }

    /**
     * Whether system back may leave the 자주 가는 곳 screen: not while A18 runs, the same rule as the
     * disabled [완료]/[저장]·[건너뛰기]·[이전]·[돌아가기]. Leaving then would let home load the old
     * recommendation (settings) or skip places_done (step 3).
     */
    public static boolean backAllowed(boolean saving) {
        return !saving;
    }

    /**
     * The A18 list: the chosen sensors, then the stored ones that were not on the map (no coordinates in
     * A5, a test sensor), which the user could not see or take off and so are kept. Without duplicates.
     */
    public static List<String> toSend(List<String> chosen, List<String> stored, Collection<String> onMap) {
        List<String> ids = new ArrayList<>();
        if (chosen != null) {
            for (String id : chosen) {
                if (!ids.contains(id)) {
                    ids.add(id);
                }
            }
        }
        if (stored != null) {
            Set<String> shown = onMap == null ? new HashSet<>() : new HashSet<>(onMap);
            for (String id : stored) {
                if (!shown.contains(id) && !ids.contains(id)) {
                    ids.add(id);
                }
            }
        }
        return ids;
    }

    private static boolean isEmpty(List<String> ids) {
        return ids == null || ids.isEmpty();
    }

    /** "고른 곳: 4번 · 7번" in the chosen order (names from A5, the id when a name is missing). */
    public static String chosenLine(List<String> ids, Map<String, String> names) {
        if (ids == null || ids.isEmpty()) {
            return "아직 고른 곳이 없어요";
        }
        StringBuilder line = new StringBuilder("고른 곳: ");
        for (int i = 0; i < ids.size(); i++) {
            if (i > 0) {
                line.append(" · ");
            }
            line.append(nameOf(ids.get(i), names));
        }
        return line.toString();
    }

    public static String nameOf(String id, Map<String, String> names) {
        String name = names == null ? null : names.get(id);
        return name == null || name.isEmpty() ? id : name;
    }

    /** Sensor id → name for the chips. */
    public static Map<String, String> names(List<SensorMapView.Sensor> sensors) {
        Map<String, String> names = new HashMap<>();
        for (SensorMapView.Sensor sensor : sensors) {
            names.put(sensor.id, sensor.name);
        }
        return names;
    }

    /**
     * Whether home shows {@link #NOTICE} now: only for an account that never went through step 3
     * ({@code places_done} absent; a new account read the step 3 guide instead), once, on a server that
     * knows 자주 가는 곳 (A3 has the field), and not on top of another notice.
     */
    public static boolean shouldNotify(boolean hasPlacesDoneKey, boolean alreadyShown, boolean serverHasPlaces,
                                       boolean otherNotice) {
        return !hasPlacesDoneKey && !alreadyShown && serverHasPlaces && !otherNotice;
    }
}
