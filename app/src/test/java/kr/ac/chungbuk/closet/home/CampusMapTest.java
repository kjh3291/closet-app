package kr.ac.chungbuk.closet.home;

import org.junit.Test;

import java.io.IOException;
import java.io.Reader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class CampusMapTest {
    @Test public void parsesShapesAndLabelsInMicrodegrees() throws IOException {
        CampusMap map = CampusMap.parse(new StringReader(
                "# comment\n"
                        + "B 36629000 127456000 36629100 127456000 36629100 127456100\n"
                        + "R1 36628000 127455000 36628500 127455500\n"
                        + "X 1 2 3 4\n"          // unknown kind
                        + "R2 36628000 127455000\n" // one point only
                        + "L 36630011 127454650 대학 본부\n"));
        assertEquals(2, map.shapes.size());
        assertEquals(CampusMap.BUILDING, map.shapes.get(0).kind);
        assertEquals(CampusMap.ROAD_MAIN, map.shapes.get(1).kind);
        assertArrayEquals(new double[] {36.628, 127.455, 36.6285, 127.4555}, map.shapes.get(1).points, 1e-9);
        assertEquals(1, map.labels.size());
        assertEquals("대학 본부", map.labels.get(0).name);
        assertEquals(36.630011, map.labels.get(0).lat, 1e-9);
        assertEquals(127.45465, map.labels.get(0).lng, 1e-9);
    }

    @Test public void pansOverTheBuildingsOnly() throws IOException {
        CampusMap map = CampusMap.parse(new StringReader(
                "B 36629000 127456000 36629100 127456000 36629100 127456100\n"
                        + "R1 36600000 127440000 36628500 127455500\n" // a road running off campus
                        + "L 36640000 127440000 멀리 있는 이름\n"));
        assertEquals(36.629, map.south, 1e-9);
        assertEquals(36.6291, map.north, 1e-9);
        assertEquals(127.456, map.west, 1e-9);
        assertEquals(127.4561, map.east, 1e-9);
    }

    @Test public void pansOverEveryShapeWithoutBuildings() throws IOException {
        CampusMap map = CampusMap.parse(new StringReader(
                "R1 36628000 127455000 36628500 127455500\n"
                        + "G 36629000 127456000 36629100 127456000 36629100 127456100\n"));
        assertEquals(36.628, map.south, 1e-9);
        assertEquals(36.6291, map.north, 1e-9);
        assertEquals(127.455, map.west, 1e-9);
        assertEquals(127.4561, map.east, 1e-9);
    }

    /** The shipped asset parses and covers the campus, including the S15 sensor (사회과학대 입구). */
    @Test public void bundledAssetCoversTheCampus() throws IOException {
        CampusMap map;
        try (Reader reader = Files.newBufferedReader(
                Paths.get("src/main/assets/" + CampusMap.ASSET), StandardCharsets.UTF_8)) {
            map = CampusMap.parse(reader);
        }
        assertTrue(map.shapes.size() > 300);
        assertTrue(map.labels.size() >= 10);
        double minLat = 90, maxLat = -90, minLng = 180, maxLng = -180;
        int buildings = 0;
        for (CampusMap.Shape shape : map.shapes) {
            if (shape.kind == CampusMap.BUILDING) {
                buildings++;
            }
            for (int i = 0; i < shape.points.length; i += 2) {
                minLat = Math.min(minLat, shape.points[i]);
                maxLat = Math.max(maxLat, shape.points[i]);
                minLng = Math.min(minLng, shape.points[i + 1]);
                maxLng = Math.max(maxLng, shape.points[i + 1]);
            }
        }
        assertTrue(buildings > 100);
        assertTrue(minLat < 36.6226 && maxLat > 36.6337);
        assertTrue(minLng < 127.4500 && maxLng > 127.4635);
    }
}
