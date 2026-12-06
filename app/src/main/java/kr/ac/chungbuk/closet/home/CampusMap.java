package kr.ac.chungbuk.closet.home;

import android.content.Context;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Campus buildings, roads and green areas behind the sensor map, read from assets/campus_map.txt.
 * tools/campus_map.py builds that file from OpenStreetMap data, so the map must show {@link #CREDIT}.
 */
final class CampusMap {
    static final String CREDIT = "© OpenStreetMap contributors";
    static final String ASSET = "campus_map.txt";

    static final int GREEN = 0;
    static final int WATER = 1;
    static final int ROAD_MAIN = 2;
    static final int ROAD_STREET = 3;
    static final int ROAD_SERVICE = 4;
    static final int BUILDING = 5;

    static final class Shape {
        final int kind;
        /** Latitude and longitude pairs in degrees: lat0, lng0, lat1, lng1, ... */
        final double[] points;

        Shape(int kind, double[] points) {
            this.kind = kind;
            this.points = points;
        }
    }

    static final class Label {
        final double lat;
        final double lng;
        final String name;

        Label(double lat, double lng, String name) {
            this.lat = lat;
            this.lng = lng;
            this.name = name;
        }
    }

    final List<Shape> shapes;
    final List<Label> labels;
    /**
     * The area the map may be panned over, in degrees: the buildings, or every shape when there are none.
     * Roads and green areas run kilometers off campus (all shapes cover about 6 × 3 km against 2 × 2 km
     * of buildings), so bounding them let a pan leave the map mostly blank. Worked out once here.
     */
    final double south;
    final double north;
    final double west;
    final double east;

    private static CampusMap cached;
    private static boolean loaded;

    private CampusMap(List<Shape> shapes, List<Label> labels) {
        this.shapes = Collections.unmodifiableList(shapes);
        this.labels = Collections.unmodifiableList(labels);
        boolean buildings = false;
        for (Shape shape : shapes) {
            buildings |= shape.kind == BUILDING;
        }
        double s = 90, n = -90, w = 180, e = -180;
        for (Shape shape : shapes) {
            if (buildings && shape.kind != BUILDING) {
                continue;
            }
            for (int i = 0; i < shape.points.length; i += 2) {
                s = Math.min(s, shape.points[i]);
                n = Math.max(n, shape.points[i]);
                w = Math.min(w, shape.points[i + 1]);
                e = Math.max(e, shape.points[i + 1]);
            }
        }
        south = s;
        north = n;
        west = w;
        east = e;
    }

    /**
     * Starts reading the asset on a background thread, so opening the map tab for the first time does not
     * parse it on the main thread. load() waits for this read if it is still running.
     */
    static void preload(Context context) {
        Context app = context.getApplicationContext();
        Thread thread = new Thread(() -> load(app), "campus-map");
        thread.setPriority(Thread.MIN_PRIORITY);
        thread.start();
    }

    /** Reads the asset once per process. Returns null when it is missing, so the map falls back to a grid. */
    static synchronized CampusMap load(Context context) {
        if (!loaded) {
            loaded = true;
            try (Reader reader = new InputStreamReader(
                    context.getAssets().open(ASSET), StandardCharsets.UTF_8)) {
                cached = parse(reader);
            } catch (IOException | RuntimeException e) {
                cached = null;
            }
        }
        return cached;
    }

    static CampusMap parse(Reader source) throws IOException {
        List<Shape> shapes = new ArrayList<>();
        List<Label> labels = new ArrayList<>();
        BufferedReader reader = new BufferedReader(source);
        String line;
        while ((line = reader.readLine()) != null) {
            if (line.isEmpty() || line.startsWith("#")) {
                continue;
            }
            String[] parts = line.split(" ");
            if (parts[0].equals("L")) {
                if (parts.length >= 4) {
                    String name = line.substring(parts[0].length() + parts[1].length() + parts[2].length() + 3);
                    labels.add(new Label(degrees(parts[1]), degrees(parts[2]), name));
                }
                continue;
            }
            int kind = kind(parts[0]);
            if (kind < 0 || parts.length < 5 || parts.length % 2 == 0) {
                continue; // unknown line or fewer than two points
            }
            double[] points = new double[parts.length - 1];
            for (int i = 1; i < parts.length; i++) {
                points[i - 1] = degrees(parts[i]);
            }
            shapes.add(new Shape(kind, points));
        }
        return new CampusMap(shapes, labels);
    }

    private static int kind(String code) {
        switch (code) {
            case "G": return GREEN;
            case "W": return WATER;
            case "R1": return ROAD_MAIN;
            case "R2": return ROAD_STREET;
            case "R3": return ROAD_SERVICE;
            case "B": return BUILDING;
            default: return -1;
        }
    }

    /** The file stores microdegrees as integers. */
    private static double degrees(String microdegrees) {
        return Long.parseLong(microdegrees) / 1e6;
    }
}
