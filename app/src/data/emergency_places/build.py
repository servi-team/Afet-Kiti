"""
Builds the emergency places bundled with the app (Assembly Areas tool).

Downloads open data and writes one compact JSON file per source to
app/src/main/assets/emergency_places/. Each source stays in its own file so its
license applies to that file alone (see README.md in this folder).

Usage (from the repository root, Python 3.9+, no extra packages):
    python app/src/data/emergency_places/build.py
"""

import csv
import io
import json
import math
import re
import sys
import time
import urllib.error
import urllib.parse
import urllib.request
from datetime import date
from pathlib import Path

OUTPUT_DIR = Path(__file__).resolve().parents[2] / "main" / "assets" / "emergency_places"

IZMIR_CSV_URL = (
    "https://openfiles.izmir.bel.tr/100104/docs/izbb-afet-ve-acil-durum-toplanma-alanlari.csv"
)
IZMIR_DATASET_URL = "https://acikveri.bizizmir.com/api/3/action/package_show?id=afet-ve-acil-durum-toplanma-alanlari"
KONYA_DATASET_URL = "https://acikveri.konya.bel.tr/api/3/action/package_show?id=toplanma-alanlari"
OVERPASS_URL = "https://overpass-api.de/api/interpreter"
USER_AGENT = "afet-kiti-data-build/1.0"

# Category ids used by the app (EmergencyPlaceCategory)
ASSEMBLY = "assembly"
HOSPITAL = "hospital"
PHARMACY = "pharmacy"
POLICE = "police"
FIRE_STATION = "fire_station"

OSM_CATEGORIES = [
    (ASSEMBLY, "emergency", "assembly_point"),
    (HOSPITAL, "amenity", "hospital"),
    (PHARMACY, "amenity", "pharmacy"),
    (POLICE, "amenity", "police"),
    (FIRE_STATION, "amenity", "fire_station"),
]

# OSM assembly points closer than this to an official one are treated as duplicates
DUPLICATE_DISTANCE_METERS = 75
COORDINATE_DECIMALS = 5  # About 1 m


def main():
    OUTPUT_DIR.mkdir(parents=True, exist_ok=True)
    izmir = build_izmir()
    konya = build_konya()
    official_assembly = izmir["places"] + konya["places"]
    osm = build_osm(official_assembly)
    for name, data in (("izmir", izmir), ("konya", konya), ("osm", osm)):
        path = OUTPUT_DIR / f"{name}.json"
        path.write_text(
            json.dumps(data, ensure_ascii=False, separators=(",", ":")) + "\n",
            encoding="utf-8",
        )
        print(f"{path.name}: {len(data['places'])} places, {path.stat().st_size // 1024} KB")


# Sources


def build_izmir():
    text = download(IZMIR_CSV_URL).decode("utf-8-sig")
    rows = csv.DictReader(io.StringIO(text), delimiter=";")
    places = []
    for row in rows:
        lat = parse_float(row["ENLEM"])
        lon = parse_float(row["BOYLAM"])
        if lat is None or lon is None:
            continue
        name = izmir_name(row["ADI"])
        road = title_case(row["YOL"])
        if road:
            road = road.replace("KümeEvleri", "Küme Evleri")
        address = join_parts(
            [
                append_suffix(title_case(row["MAHALLE"]), "Mah."),
                join_parts([road, number(row["KAPINO"])], " "),
                title_case(row["ILCE"]),
            ]
        )
        places.append(place(ASSEMBLY, lat, lon, name, address))
    return source_file("izmir", dataset_date(IZMIR_DATASET_URL), places)


def build_konya():
    resource = find_resource(KONYA_DATASET_URL, "geojson")
    collection = json.loads(download(resource["url"]).decode("utf-8"))
    places = []
    for feature in collection["features"]:
        center = geometry_center(feature["geometry"])
        if center is None:
            continue
        name = clean(feature["properties"].get("ADI"))
        places.append(place(ASSEMBLY, center[1], center[0], name, None))
    resource_date = (resource.get("last_modified") or resource.get("created") or "")[:10]
    return source_file("konya", resource_date or None, places)


def build_osm(official_assembly):
    # One query per category keeps each request small enough for the public Overpass server
    elements = []
    osm_date = ""
    for _, key, value in OSM_CATEGORIES:
        query = (
            "[out:json][timeout:300];"
            'area["ISO3166-1"="TR"][admin_level=2]->.tr;'
            f'nwr["{key}"="{value}"](area.tr);'
            "out center tags;"
        )
        body = urllib.parse.urlencode({"data": query}).encode("utf-8")
        response = json.loads(download_with_retry(OVERPASS_URL, body).decode("utf-8"))
        elements.extend(response["elements"])
        osm_date = response.get("osm3s", {}).get("timestamp_osm_base", "")[:10] or osm_date
        print(f"OSM {key}={value}: {len(response['elements'])}")

    official_index = GridIndex(official_assembly)
    places = []
    seen = set()
    for element in elements:
        tags = element.get("tags", {})
        category = osm_category(tags)
        if category is None:
            continue
        lat = element.get("lat", element.get("center", {}).get("lat"))
        lon = element.get("lon", element.get("center", {}).get("lon"))
        if lat is None or lon is None:
            continue
        key = (element["type"], element["id"])
        if key in seen:
            continue
        seen.add(key)
        if category == ASSEMBLY and official_index.has_near(lat, lon, DUPLICATE_DISTANCE_METERS):
            continue
        name = clean(tags.get("name:tr") or tags.get("name"))
        places.append(place(category, lat, lon, name, osm_address(tags)))

    places.sort(key=lambda p: (p[0], p[1], p[2]))
    return source_file("osm", osm_date or date.today().isoformat(), places)


def osm_category(tags):
    for category, key, value in OSM_CATEGORIES:
        if tags.get(key) == value:
            return category
    return None


def osm_address(tags):
    street = join_parts([clean(tags.get("addr:street")), clean(tags.get("addr:housenumber"))], " ")
    area = clean(
        tags.get("addr:district") or tags.get("addr:suburb") or tags.get("addr:city")
    )
    return join_parts([clean(tags.get("addr:neighbourhood")), street, area]) or None


# Output format


def source_file(source_id, data_date, places):
    """
    {"source": id, "date": "YYYY-MM-DD", "places": [[category, lat, lon, name, address], ...]}
    name and address may be null.
    """
    return {"source": source_id, "date": data_date, "places": places}


def place(category, lat, lon, name, address):
    return [
        category,
        round(lat, COORDINATE_DECIMALS),
        round(lon, COORDINATE_DECIMALS),
        name or None,
        address or None,
    ]


# Helpers


def download(url, body=None):
    request = urllib.request.Request(url, data=body, headers={"User-Agent": USER_AGENT})
    with urllib.request.urlopen(request, timeout=360) as response:
        return response.read()


def download_with_retry(url, body=None, attempts=4):
    for attempt in range(1, attempts + 1):
        try:
            return download(url, body)
        except (urllib.error.HTTPError, urllib.error.URLError, TimeoutError) as error:
            if attempt == attempts:
                raise
            wait = 30 * attempt
            print(f"  {error}, retrying in {wait} s")
            time.sleep(wait)
    raise AssertionError("unreachable")


def dataset(url):
    return json.loads(download(url).decode("utf-8"))["result"]


def dataset_date(url):
    modified = dataset(url).get("metadata_modified") or ""
    return modified[:10] or None


def find_resource(url, resource_format):
    for resource in dataset(url)["resources"]:
        if (resource.get("format") or "").lower() == resource_format:
            return resource
    raise ValueError(f"No {resource_format} resource in {url}")


def parse_float(value):
    try:
        return float(value.replace(",", "."))
    except (AttributeError, ValueError):
        return None


def clean(value):
    if value is None:
        return None
    value = re.sub(r"\s+", " ", str(value)).strip()
    return value or None


def number(value):
    value = clean(value)
    return f"No:{value}" if value else None


def append_suffix(value, suffix):
    return f"{value} {suffix}" if value else None


def join_parts(parts, separator=", "):
    return separator.join(p for p in parts if p)


IZMIR_NUMBERED_NAME = re.compile(r"^(\d+)\s*NO\s*'?\s*LU\s+AFET VE ACİL DURUM TOPLANMA ALANI$")


def izmir_name(value):
    """Most names are "1 NO LU AFET VE ACİL DURUM TOPLANMA ALANI"; the app shows the number."""
    value = clean(value)
    if value is None:
        return None
    match = IZMIR_NUMBERED_NAME.match(value.upper())
    if match:
        return f"{match.group(1)} No'lu Toplanma Alanı"
    return title_case(value)


def turkish_lower(text):
    return text.replace("I", "ı").replace("İ", "i").lower()


def turkish_upper(text):
    return text.replace("i", "İ").replace("ı", "I").upper()


def title_case(value):
    """Title cases words written in capitals ("ÇAKABEY" -> "Çakabey"), keeps mixed-case words."""
    value = clean(value)
    if value is None:
        return None
    words = []
    for word in value.split(" "):
        letters = [c for c in word if c.isalpha()]
        if letters and all(c.isupper() for c in letters):
            lower = turkish_lower(word)
            word = turkish_upper(lower[0]) + lower[1:]
        words.append(word)
    return " ".join(words)


def geometry_center(geometry):
    """Center of a polygon's bounding box (good enough to navigate to a park or school yard)."""
    points = []

    def collect(coordinates):
        if coordinates and isinstance(coordinates[0], (int, float)):
            points.append(coordinates)
        else:
            for c in coordinates:
                collect(c)

    collect(geometry.get("coordinates") or [])
    if not points:
        return None
    lons = [p[0] for p in points]
    lats = [p[1] for p in points]
    return (min(lons) + max(lons)) / 2, (min(lats) + max(lats)) / 2


class GridIndex:
    """Finds nearby places without comparing every pair."""

    CELL_DEGREES = 0.01

    def __init__(self, places):
        self.cells = {}
        for p in places:
            self.cells.setdefault(self.cell(p[1], p[2]), []).append((p[1], p[2]))

    def cell(self, lat, lon):
        return int(math.floor(lat / self.CELL_DEGREES)), int(math.floor(lon / self.CELL_DEGREES))

    def has_near(self, lat, lon, meters):
        row, col = self.cell(lat, lon)
        for dr in (-1, 0, 1):
            for dc in (-1, 0, 1):
                for other in self.cells.get((row + dr, col + dc), []):
                    if distance_meters(lat, lon, other[0], other[1]) <= meters:
                        return True
        return False


def distance_meters(lat1, lon1, lat2, lon2):
    radius = 6371000
    phi1, phi2 = math.radians(lat1), math.radians(lat2)
    d_phi = phi2 - phi1
    d_lambda = math.radians(lon2 - lon1)
    a = math.sin(d_phi / 2) ** 2 + math.cos(phi1) * math.cos(phi2) * math.sin(d_lambda / 2) ** 2
    return 2 * radius * math.asin(math.sqrt(a))


if __name__ == "__main__":
    sys.exit(main())
