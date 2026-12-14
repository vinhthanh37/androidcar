#!/usr/bin/env python3
"""
AutoCar OS - Vietnam Speed Camera Data Pipeline
1. Fetches speed cameras from OpenStreetMap Overpass API (Vietnam)
2. Merges optional local text/CSV file (--extra-txt)
3. Deduplicates within Haversine < 50m AND bearing +/- 30 deg
4. Exports:
   - cameras_review.csv
   - cameras_remote.json
   - cameras_encrypted.db (SQLCipher encrypted, key matched with NDK native-lib.cpp)
   - Copies cameras_encrypted.db into ../android-app/app/src/main/assets/
"""

import argparse
import csv
import json
import math
import os
import shutil
from pathlib import Path
from typing import List, Dict, Any

import requests
from sqlcipher3 import dbapi2 as sqlcipher

# Must match OBFUSCATED_DB_KEY in android-app/app/src/main/cpp/native-lib.cpp
SQLCIPHER_KEY = "AutoCarOS_2026_SQLCipher_Key_#91"

OVERPASS_URL = "https://overpass-api.de/api/interpreter"
OVERPASS_QUERY = """
[out:json][timeout:25];
area["ISO3166-1"="VN"][admin_level=2]->.vn;
(
  node["highway"="speed_camera"](area.vn);
  node["enforcement"="maxspeed"](area.vn);
);
out body;
"""

FALLBACK_SAMPLE_CAMERAS = [
    {"lat": 10.7769, "lon": 106.7009, "speed_limit": 60, "bearing": 90.0, "type": "speed_camera", "note": "Trung tâm Q1, TP.HCM"},
    {"lat": 10.7950, "lon": 106.7218, "speed_limit": 60, "bearing": 45.0, "type": "speed_camera", "note": "Cầu Sài Gòn"},
    {"lat": 10.8231, "lon": 106.6297, "speed_limit": 60, "bearing": 180.0, "type": "speed_camera", "note": "Quốc lộ 1A - Q12"},
    {"lat": 10.7412, "lon": 106.6120, "speed_limit": 50, "bearing": 270.0, "type": "speed_camera", "note": "Võ Văn Kiệt - Bình Tân"},
    {"lat": 21.0285, "lon": 105.8542, "speed_limit": 50, "bearing": 0.0, "type": "speed_camera", "note": "Hoàn Kiếm, Hà Nội"},
    {"lat": 21.0031, "lon": 105.8201, "speed_limit": 60, "bearing": 120.0, "type": "speed_camera", "note": "Ngã Tư Sở, Hà Nội"},
    {"lat": 20.9558, "lon": 105.8820, "speed_limit": 100, "bearing": 135.0, "type": "speed_camera", "note": "Cao tốc Pháp Vân - Cầu Giẽ"},
    {"lat": 16.0544, "lon": 108.2022, "speed_limit": 60, "bearing": 90.0, "type": "speed_camera", "note": "Cầu Rồng, Đà Nẵng"},
]


def haversine_meters(lat1: float, lon1: float, lat2: float, lon2: float) -> float:
    r = 6371000.0
    p1, p2 = math.radians(lat1), math.radians(lat2)
    dp = math.radians(lat2 - lat1)
    dl = math.radians(lon2 - lon1)
    a = math.sin(dp / 2) ** 2 + math.cos(p1) * math.cos(p2) * math.sin(dl / 2) ** 2
    return 2 * r * math.atan2(math.sqrt(a), math.sqrt(1 - a))


def angle_diff(a: float, b: float) -> float:
    diff = abs(a - b) % 360.0
    return 360.0 - diff if diff > 180.0 else diff


def parse_int_speed(val: Any, default: int = 60) -> int:
    if val is None:
        return default
    digits = "".join(ch for ch in str(val) if ch.isdigit())
    if not digits:
        return default
    spd = int(digits)
    return spd if 10 <= spd <= 150 else default


def parse_bearing(tags: Dict[str, Any]) -> float:
    for key in ("direction", "bearing"):
        if key in tags:
            try:
                return float(tags[key]) % 360.0
            except ValueError:
                pass
    return -1.0


def fetch_overpass_cameras() -> List[Dict[str, Any]]:
    print("Fetching speed cameras from OpenStreetMap Overpass API (Vietnam)...")
    try:
        resp = requests.post(OVERPASS_URL, data={"data": OVERPASS_QUERY}, timeout=30)
        resp.raise_for_status()
        data = resp.json()
        elements = data.get("elements", [])
        cams = []
        for el in elements:
            if "lat" in el and "lon" in el:
                tags = el.get("tags", {})
                cams.append({
                    "lat": float(el["lat"]),
                    "lon": float(el["lon"]),
                    "speed_limit": parse_int_speed(tags.get("maxspeed"), 60),
                    "bearing": parse_bearing(tags),
                    "type": tags.get("highway", "speed_camera"),
                    "note": tags.get("name", tags.get("ref", "OSM Camera")),
                })
        print(f"Fetched {len(cams)} cameras from Overpass API.")
        return cams
    except Exception as exc:
        print(f"Overpass API unavailable ({exc}). Using fallback Vietnam sample dataset.")
        return []


def load_extra_txt(path: Path) -> List[Dict[str, Any]]:
    cams = []
    if not path.exists():
        return cams
    with path.open("r", encoding="utf-8") as f:
        for line in f:
            line = line.strip()
            if not line or line.startswith("#"):
                continue
            parts = [p.strip() for p in line.split(",")]
            if len(parts) < 2:
                continue
            try:
                lat = float(parts[0])
                lon = float(parts[1])
                speed = parse_int_speed(parts[2], 60) if len(parts) > 2 else 60
                bearing = float(parts[3]) if len(parts) > 3 else -1.0
                note = parts[4] if len(parts) > 4 else "Custom"
                cams.append({
                    "lat": lat,
                    "lon": lon,
                    "speed_limit": speed,
                    "bearing": bearing,
                    "type": "speed_camera",
                    "note": note,
                })
            except ValueError:
                continue
    print(f"Loaded {len(cams)} cameras from {path}")
    return cams


def deduplicate_cameras(raw: List[Dict[str, Any]]) -> List[Dict[str, Any]]:
    deduped: List[Dict[str, Any]] = []
    for cam in raw:
        is_dup = False
        for existing in deduped:
            dist = haversine_meters(cam["lat"], cam["lon"], existing["lat"], existing["lon"])
            if dist < 50.0:
                if cam["bearing"] < 0 or existing["bearing"] < 0:
                    is_dup = True
                    break
                if angle_diff(cam["bearing"], existing["bearing"]) <= 30.0:
                    is_dup = True
                    break
        if not is_dup:
            deduped.append(cam)
    return deduped


def export_csv(cams: List[Dict[str, Any]], out_path: Path) -> None:
    with out_path.open("w", newline="", encoding="utf-8") as f:
        writer = csv.DictWriter(f, fieldnames=["id", "lat", "lon", "speed_limit", "bearing", "type", "note"])
        writer.writeheader()
        for idx, c in enumerate(cams, start=1):
            writer.writerow({"id": idx, **c})
    print(f"Exported CSV: {out_path} ({len(cams)} rows)")


def export_json(cams: List[Dict[str, Any]], out_path: Path) -> None:
    payload = [{"id": idx, **c} for idx, c in enumerate(cams, start=1)]
    out_path.write_text(json.dumps(payload, ensure_ascii=False, indent=2), encoding="utf-8")
    print(f"Exported JSON: {out_path}")


def export_sqlcipher_db(cams: List[Dict[str, Any]], db_path: Path) -> None:
    if db_path.exists():
        db_path.unlink()
    conn = sqlcipher.connect(str(db_path))
    cur = conn.cursor()
    cur.execute(f"PRAGMA key = '{SQLCIPHER_KEY}';")
    cur.execute("PRAGMA cipher_compatibility = 4;")
    cur.execute("""
        CREATE TABLE cameras (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            lat REAL NOT NULL,
            lon REAL NOT NULL,
            speed_limit INTEGER NOT NULL,
            bearing REAL NOT NULL DEFAULT -1,
            type TEXT NOT NULL DEFAULT 'speed_camera',
            note TEXT DEFAULT ''
        );
    """)
    cur.execute("CREATE INDEX idx_cameras_lat_lon ON cameras(lat, lon);")
    cur.executemany(
        "INSERT INTO cameras (lat, lon, speed_limit, bearing, type, note) VALUES (?, ?, ?, ?, ?, ?);",
        [(c["lat"], c["lon"], c["speed_limit"], c["bearing"], c["type"], c["note"]) for c in cams],
    )
    conn.commit()
    conn.close()
    print(f"Exported SQLCipher DB: {db_path}")


def main() -> None:
    parser = argparse.ArgumentParser(description="Build encrypted Vietnam speed camera DB for AutoCar OS")
    parser.add_argument("--extra-txt", type=str, default="", help="Optional CSV/TXT file: lat,lon,speed,bearing,note")
    parser.add_argument("--skip-overpass", action="store_true", help="Skip Overpass API and use sample data")
    args = parser.parse_args()

    script_dir = Path(__file__).resolve().parent
    raw_cams: List[Dict[str, Any]] = []
    if not args.skip_overpass:
        raw_cams.extend(fetch_overpass_cameras())
    if args.extra_txt:
        raw_cams.extend(load_extra_txt(Path(args.extra_txt)))

    # Always ensure sample cameras are present if Overpass returned few/no results
    if len(raw_cams) < len(FALLBACK_SAMPLE_CAMERAS):
        raw_cams.extend(FALLBACK_SAMPLE_CAMERAS)

    deduped = deduplicate_cameras(raw_cams)
    print(f"Total after deduplication (<50m & +/-30°): {len(deduped)}")

    csv_path = script_dir / "cameras_review.csv"
    json_path = script_dir / "cameras_remote.json"
    db_path = script_dir / "cameras_encrypted.db"

    export_csv(deduped, csv_path)
    export_json(deduped, json_path)
    export_sqlcipher_db(deduped, db_path)

    assets_dir = script_dir.parent / "android-app" / "app" / "src" / "main" / "assets"
    assets_dir.mkdir(parents=True, exist_ok=True)
    dest_db = assets_dir / "cameras_encrypted.db"
    shutil.copy2(db_path, dest_db)
    print(f"Copied encrypted DB to Android assets: {dest_db}")


if __name__ == "__main__":
    main()
