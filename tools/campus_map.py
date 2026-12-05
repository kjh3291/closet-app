"""Builds app/src/main/assets/campus_map.txt, the 2D campus background of the sensor map (SensorMapView).

Input: an Overpass API JSON export (``out geom``) of the Chungbuk National University campus. Query used:

    [out:json][timeout:60];
    (way["building"](36.620,127.447,36.637,127.466);
     way["highway"](36.620,127.447,36.637,127.466);
     way["leisure"~"pitch|park|track"](36.620,127.447,36.637,127.466);
     way["landuse"~"grass|forest"](36.620,127.447,36.637,127.466);
     way["natural"~"water|wood"](36.620,127.447,36.637,127.466););
    out geom;

Run: python tools/campus_map.py campus.json app/src/main/assets/campus_map.txt

Output lines (coordinates are latitude and longitude in microdegrees, as integers):
    G lat lng lat lng ...   green area (park, pitch, grass, wood)
    W lat lng ...           water
    B lat lng ...           building
    R1 / R2 / R3 lat lng ...  road: 1 main, 2 street, 3 service road
    L lat lng name          label for a main building
The data is (c) OpenStreetMap contributors, ODbL; the app shows that credit on the map.
"""
import json
import math
import re
import sys

SOUTH, WEST, NORTH, EAST = 36.620, 127.447, 36.637, 127.466
TOLERANCE_M = 1.0

ROADS = {
    "secondary": 1, "secondary_link": 1, "tertiary": 1, "tertiary_link": 1, "primary": 1, "primary_link": 1,
    "residential": 2, "unclassified": 2, "road": 2,
    "service": 3,
}
GREEN = {("leisure", "pitch"), ("leisure", "park"), ("leisure", "track"),
         ("landuse", "grass"), ("landuse", "forest"), ("natural", "wood")}

# Main buildings that get a name on the map: OSM name -> short label.
LABELS = {
    "대학본부 (N10)": "대학본부",
    "중앙도서관 신관 (N12)": "중앙도서관",
    "신학생회관 (E3)": "신학생회관",
    "개신문화관 (E2)": "개신문화관",
    "공학관 (E8-1)": "공학관",
    "자연과학대학 본관 (S1-1)": "자연대",
    "사회과학대학 본관 (N15)": "사회과학대",
    "인문대학 본관 (N16-1)": "인문대",
    "경영대학 본관 (N13)": "경영대",
    "법학전문대학원 (N2)": "법학전문대학원",
    "사범대학 강의동 (E1-2)": "사범대",
    "농업생명과학대학 강의동 (S21-4)": "농생대",
    "수의과대학 및 동물의료센터 (E12-1)": "수의대",
    "의과대학1호관 (E7-1)": "의대",
    "충북대학교 병원": "충북대병원",
    "양성재": "양성재",
    "글로컬교육스포츠센터": "스포츠센터",
    "충북대학교 박물관 (S9)": "박물관",
}

METERS_PER_DEGREE_LAT = 110_540
METERS_PER_DEGREE_LNG = 111_320


def to_xy(point, cos):
    return point["lon"] * METERS_PER_DEGREE_LNG * cos, point["lat"] * METERS_PER_DEGREE_LAT


def simplify(points, cos):
    """Douglas-Peucker in meters."""
    if len(points) < 3:
        return points
    xy = [to_xy(p, cos) for p in points]
    keep = [False] * len(points)
    keep[0] = keep[-1] = True
    stack = [(0, len(points) - 1)]
    while stack:
        first, last = stack.pop()
        (ax, ay), (bx, by) = xy[first], xy[last]
        length = math.hypot(bx - ax, by - ay)
        best, index = -1.0, -1
        for i in range(first + 1, last):
            px, py = xy[i]
            if length == 0:
                distance = math.hypot(px - ax, py - ay)
            else:
                distance = abs((bx - ax) * (ay - py) - (ax - px) * (by - ay)) / length
            if distance > best:
                best, index = distance, i
        if best > TOLERANCE_M:
            keep[index] = True
            stack.append((first, index))
            stack.append((index, last))
    return [p for p, k in zip(points, keep) if k]


def inside(points):
    return any(SOUTH <= p["lat"] <= NORTH and WEST <= p["lon"] <= EAST for p in points)


def coords(points):
    return " ".join(f'{round(p["lat"] * 1e6)} {round(p["lon"] * 1e6)}' for p in points)


def main(source, target):
    elements = json.load(open(source, encoding="utf-8"))["elements"]
    cos = math.cos(math.radians((SOUTH + NORTH) / 2))
    green, water, buildings, roads, labels = [], [], [], {1: [], 2: [], 3: []}, []
    for element in elements:
        tags = element.get("tags", {})
        points = element.get("geometry") or []
        if element["type"] != "way" or len(points) < 2 or not inside(points):
            continue
        line = coords(simplify(points, cos))
        if "building" in tags:
            buildings.append(line)
            label = LABELS.get(tags.get("name", ""))
            if label:
                lat = sum(p["lat"] for p in points) / len(points)
                lng = sum(p["lon"] for p in points) / len(points)
                labels.append(f"L {round(lat * 1e6)} {round(lng * 1e6)} {label}")
        elif tags.get("highway") in ROADS and tags.get("area") != "yes":
            roads[ROADS[tags["highway"]]].append(line)
        elif tags.get("natural") == "water":
            water.append(line)
        elif any((key, tags.get(key)) in GREEN for key in ("leisure", "landuse", "natural")):
            green.append(line)
    missing = set(LABELS.values()) - {re.sub(r"^L \d+ \d+ ", "", l) for l in labels}
    if missing:
        print("labels not found:", ", ".join(sorted(missing)), file=sys.stderr)
    with open(target, "w", encoding="utf-8", newline="\n") as out:
        out.write("# Campus background for SensorMapView. Data (c) OpenStreetMap contributors, ODbL.\n")
        out.write("# Built by tools/campus_map.py; see that file for the format and how to rebuild.\n")
        for line in green:
            out.write("G " + line + "\n")
        for line in water:
            out.write("W " + line + "\n")
        for rank in (3, 2, 1):  # minor roads first, so main roads draw on top
            for line in roads[rank]:
                out.write(f"R{rank} " + line + "\n")
        for line in buildings:
            out.write("B " + line + "\n")
        for line in labels:
            out.write(line + "\n")
    print(f"green {len(green)}, water {len(water)}, roads {sum(len(v) for v in roads.values())}, "
          f"buildings {len(buildings)}, labels {len(labels)}")


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2])
