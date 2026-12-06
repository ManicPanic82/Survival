#!/usr/bin/env python3
"""Generate a real world overview MBTiles archive from Natural Earth data.

Natural Earth (https://www.naturalearthdata.com) is public-domain cartography.
This script renders land, lakes, rivers, country borders, a graticule and
place labels into a standard raster MBTiles file that the Survival Android app
can display offline through its offline map engine.

Usage:
    python generate_world_basemap.py --data-dir NATURAL_EARTH_DIR --output world.mbtiles
        [--min-zoom 0] [--max-zoom 6]

NATURAL_EARTH_DIR must contain the extracted 50m shapefile folders:
    ne_50m_admin_0_countries/
    ne_50m_lakes/
    ne_50m_rivers_lake_centerlines/
    ne_50m_populated_places_simple/

Download them from https://naciscdn.org/naturalearth/50m/{cultural,physical}/.

Requires: pillow, pyshp (pip install pillow pyshp)
"""

import argparse
import math
import os
import sqlite3
import sys
from collections import defaultdict

from PIL import Image, ImageDraw, ImageFont
import shapefile

TILE_SIZE = 256
MAX_LAT = 85.05112878

OCEAN = (158, 191, 214)
LAND = (232, 226, 205)
COAST = (110, 105, 90)
BORDER = (138, 132, 114)
RIVER = (126, 168, 202)
LAKE = OCEAN
GRATICULE = (176, 201, 220)
COUNTRY_TEXT = (54, 54, 44)
CITY_TEXT = (40, 40, 36)
CITY_DOT = (150, 64, 52)

FONT_CANDIDATES = [
    r"C:\Windows\Fonts\arial.ttf",
    r"C:\Windows\Fonts\segoeui.ttf",
    "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf",
    "/usr/share/fonts/truetype/liberation/LiberationSans-Regular.ttf",
]


def find_font() -> str | None:
    for path in FONT_CANDIDATES:
        if os.path.isfile(path):
            return path
    return None


def load_font(path: str | None, size: int):
    if path:
        try:
            return ImageFont.truetype(path, size)
        except OSError:
            pass
    return ImageFont.load_default()


def project(lon: float, lat: float, world_px: float) -> tuple[float, float]:
    lat = max(-MAX_LAT, min(MAX_LAT, lat))
    x = (lon + 180.0) / 360.0 * world_px
    rad = math.radians(lat)
    y = (1.0 - math.log(math.tan(rad) + 1.0 / math.cos(rad)) / math.pi) / 2.0 * world_px
    return x, y


def rings_of(shape) -> list[list[tuple[float, float]]]:
    points = shape.points
    parts = list(shape.parts) + [len(points)]
    return [points[parts[i] : parts[i + 1]] for i in range(len(parts) - 1)]


def simplify(points, epsilon: float):
    """Iterative Ramer-Douglas-Peucker simplification in pixel space."""
    if len(points) < 3 or epsilon <= 0:
        return points
    keep = [False] * len(points)
    keep[0] = keep[-1] = True
    stack = [(0, len(points) - 1)]
    while stack:
        start, end = stack.pop()
        if end <= start + 1:
            continue
        ax, ay = points[start]
        bx, by = points[end]
        dx, dy = bx - ax, by - ay
        norm = math.hypot(dx, dy)
        best, best_index = -1.0, -1
        for i in range(start + 1, end):
            px, py = points[i]
            if norm == 0:
                dist = math.hypot(px - ax, py - ay)
            else:
                dist = abs(dy * px - dx * py + bx * ay - by * ax) / norm
            if dist > best:
                best, best_index = dist, i
        if best > epsilon:
            keep[best_index] = True
            stack.append((start, best_index))
            stack.append((best_index, end))
    return [point for point, kept in zip(points, keep) if kept]


def bbox(points):
    xs = [p[0] for p in points]
    ys = [p[1] for p in points]
    if not xs:
        return None
    return min(xs), min(ys), max(xs), max(ys)


def union_bbox(boxes):
    boxes = [b for b in boxes if b]
    if not boxes:
        return None
    return (
        min(b[0] for b in boxes),
        min(b[1] for b in boxes),
        max(b[2] for b in boxes),
        max(b[3] for b in boxes),
    )


def load_shapes(path: str):
    with shapefile.Reader(path) as reader:
        records = [record.as_dict() for record in reader.iterRecords()]
        shapes = list(reader.iterShapes())
    return records, shapes


def build_features(data_dir: str, world_px: float):
    """Projects Natural Earth features into world-pixel space for one zoom."""
    countries, lakes, rivers, places = [], [], [], []
    epsilon = 0.75

    records, shapes = load_shapes(
        os.path.join(
            data_dir, "ne_50m_admin_0_countries", "ne_50m_admin_0_countries.shp"
        )
    )
    for record, shape in zip(records, shapes):
        rings = [
            simplify([project(x, y, world_px) for x, y in ring], epsilon)
            for ring in rings_of(shape)
        ]
        box = union_bbox([bbox(r) for r in rings])
        if not box:
            continue
        countries.append(
            {
                "rings": rings,
                "bbox": box,
                "name": record.get("NAME") or record.get("ADMIN") or "",
                "label_xy": project(
                    record.get("LABEL_X") or 0, record.get("LABEL_Y") or 0, world_px
                ),
                "labelrank": record.get("LABELRANK") or 10,
            }
        )

    records, shapes = load_shapes(
        os.path.join(data_dir, "ne_50m_lakes", "ne_50m_lakes.shp")
    )
    for record, shape in zip(records, shapes):
        rings = [
            simplify([project(x, y, world_px) for x, y in ring], epsilon)
            for ring in rings_of(shape)
        ]
        box = union_bbox([bbox(r) for r in rings])
        if box:
            lakes.append({"rings": rings, "bbox": box})

    records, shapes = load_shapes(
        os.path.join(
            data_dir,
            "ne_50m_rivers_lake_centerlines",
            "ne_50m_rivers_lake_centerlines.shp",
        )
    )
    for record, shape in zip(records, shapes):
        lines = [
            simplify([project(x, y, world_px) for x, y in ring], epsilon)
            for ring in rings_of(shape)
        ]
        box = union_bbox([bbox(line) for line in lines])
        if box:
            rivers.append(
                {
                    "lines": lines,
                    "bbox": box,
                    "scalerank": record.get("scalerank") or 10,
                }
            )

    records, shapes = load_shapes(
        os.path.join(
            data_dir,
            "ne_50m_populated_places_simple",
            "ne_50m_populated_places_simple.shp",
        )
    )
    for record, shape in zip(records, shapes):
        if not shape.points:
            continue
        x, y = project(shape.points[0][0], shape.points[0][1], world_px)
        places.append(
            {
                "xy": (x, y),
                "name": record.get("name") or "",
                "pop": record.get("pop_max") or 0,
                "scalerank": record.get("scalerank") or 10,
            }
        )

    return countries, lakes, rivers, places


def bucketize(features, key, count, buckets):
    for feature in features:
        x0, y0, x1, y1 = feature["bbox"]
        tx0, ty0 = max(0, int(x0 // TILE_SIZE)), max(0, int(y0 // TILE_SIZE))
        tx1, ty1 = (
            min(count - 1, int(x1 // TILE_SIZE)),
            min(count - 1, int(y1 // TILE_SIZE)),
        )
        for ty in range(ty0, ty1 + 1):
            for tx in range(tx0, tx1 + 1):
                buckets[(tx, ty)][key].append(feature)


def draw_graticule(draw, tx, ty, zoom):
    spacing = 60 if zoom <= 2 else 30 if zoom <= 4 else 15 if zoom <= 6 else 10
    origin_x, origin_y = tx * TILE_SIZE, ty * TILE_SIZE
    world_px = TILE_SIZE << zoom
    for lon in range(-180, 181, spacing):
        x = (lon + 180) / 360 * world_px - origin_x
        if 0 <= x < TILE_SIZE:
            draw.line([(x, 0), (x, TILE_SIZE)], fill=GRATICULE, width=1)
    lat = -80
    while lat <= 80:
        _, y = project(0, lat, world_px)
        y -= origin_y
        if 0 <= y < TILE_SIZE:
            draw.line([(0, y), (TILE_SIZE, y)], fill=GRATICULE, width=1)
        lat += spacing


def label_plan(zoom, countries, places, font_path):
    """Decide which labels to draw and on which tile."""
    labels = []
    country_sizes = {2: 9, 3: 10, 4: 11, 5: 12, 6: 13, 7: 14}
    country_rank = {2: 2, 3: 3, 4: 4, 5: 5, 6: 6, 7: 7}
    city_size = {4: 8, 5: 9, 6: 10, 7: 11}
    city_min_pop = {4: 8_000_000, 5: 3_000_000, 6: 1_000_000, 7: 400_000}

    if zoom in country_sizes:
        font = load_font(font_path, country_sizes[zoom])
        limit = country_rank.get(zoom, 10)
        for country in countries:
            if not country["name"]:
                continue
            if country["labelrank"] > limit:
                continue
            x, y = country["label_xy"]
            labels.append(
                {
                    "tile": (int(x // TILE_SIZE), int(y // TILE_SIZE)),
                    "xy": (x, y),
                    "text": country["name"],
                    "font": font,
                    "fill": COUNTRY_TEXT,
                    "priority": country["labelrank"],
                }
            )

    if zoom in city_size:
        font = load_font(font_path, city_size[zoom])
        minimum = city_min_pop[zoom]
        for place in places:
            if place["pop"] < minimum or not place["name"]:
                continue
            x, y = place["xy"]
            labels.append(
                {
                    "tile": (int(x // TILE_SIZE), int(y // TILE_SIZE)),
                    "xy": (x, y),
                    "text": place["name"],
                    "font": font,
                    "fill": CITY_TEXT,
                    "priority": 100 - min(place["scalerank"], 10),
                    "dot": True,
                }
            )
    return labels


def _png_bytes(image) -> bytes:
    import io

    out = io.BytesIO()
    image.save(out, format="PNG", compress_level=6)
    return out.getvalue()


def render(zoom, countries, lakes, rivers, places, font_path, output_db):
    count = 1 << zoom
    buckets = defaultdict(lambda: {"countries": [], "lakes": [], "rivers": []})
    bucketize(countries, "countries", count, buckets)
    bucketize(lakes, "lakes", count, buckets)
    bucketize(rivers, "rivers", count, buckets)

    labels_by_tile = defaultdict(list)
    for label in label_plan(zoom, countries, places, font_path):
        labels_by_tile[label["tile"]].append(label)

    written = 0
    for ty in range(count):
        for tx in range(count):
            bucket = buckets.get((tx, ty))
            tile_labels = labels_by_tile.get((tx, ty))
            image = Image.new("RGB", (TILE_SIZE, TILE_SIZE), OCEAN)
            if bucket or tile_labels:
                draw = ImageDraw.Draw(image)
                ox, oy = tx * TILE_SIZE, ty * TILE_SIZE

                if bucket:
                    for feature in bucket["countries"]:
                        for ring in feature["rings"]:
                            draw.polygon([(x - ox, y - oy) for x, y in ring], fill=LAND)
                    for feature in bucket["lakes"]:
                        for ring in feature["rings"]:
                            draw.polygon([(x - ox, y - oy) for x, y in ring], fill=LAKE)
                    for feature in bucket["rivers"]:
                        for line in feature["lines"]:
                            draw.line(
                                [(x - ox, y - oy) for x, y in line],
                                fill=RIVER,
                                width=2 if zoom >= 5 else 1,
                            )
                    for feature in bucket["countries"]:
                        for ring in feature["rings"]:
                            draw.line(
                                [(x - ox, y - oy) for x, y in ring], fill=COAST, width=1
                            )

                draw_graticule(draw, tx, ty, zoom)

                if tile_labels:
                    placed = []
                    for label in sorted(tile_labels, key=lambda item: item["priority"]):
                        cx, cy = label["xy"][0] - ox, label["xy"][1] - oy
                        box = draw.textbbox(
                            (cx, cy),
                            label["text"],
                            font=label["font"],
                            anchor="mm",
                            stroke_width=2,
                        )
                        if (
                            box[0] < 2
                            or box[1] < 2
                            or box[2] > TILE_SIZE - 2
                            or box[3] > TILE_SIZE - 2
                        ):
                            continue
                        if any(
                            not (
                                box[2] < p[0]
                                or box[0] > p[2]
                                or box[3] < p[1]
                                or box[1] > p[3]
                            )
                            for p in placed
                        ):
                            continue
                        placed.append(box)
                        if label.get("dot"):
                            draw.ellipse(
                                [cx - 2, cy - 2, cx + 2, cy + 2], fill=CITY_DOT
                            )
                        draw.text(
                            (cx, cy),
                            label["text"],
                            font=label["font"],
                            fill=label["fill"],
                            anchor="mm",
                            stroke_width=2,
                            stroke_fill=(245, 243, 234),
                        )

            output_db.execute(
                "INSERT INTO tiles VALUES (?, ?, ?, ?)",
                (zoom, tx, count - 1 - ty, _png_bytes(image)),
            )
            written += 1
        output_db.commit()
    print(f"zoom {zoom}: {written} tiles", flush=True)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--data-dir", required=True)
    parser.add_argument("--output", required=True)
    parser.add_argument("--min-zoom", type=int, default=0)
    parser.add_argument("--max-zoom", type=int, default=6)
    parser.add_argument("--name", default="World Overview")
    args = parser.parse_args()

    if os.path.exists(args.output):
        os.remove(args.output)
    db = sqlite3.connect(args.output)
    db.execute("CREATE TABLE metadata (name TEXT, value TEXT)")
    db.execute(
        "CREATE TABLE tiles (zoom_level INTEGER, tile_column INTEGER, tile_row INTEGER, tile_data BLOB)"
    )
    db.execute(
        "CREATE UNIQUE INDEX tile_index ON tiles (zoom_level, tile_column, tile_row)"
    )
    db.executemany(
        "INSERT INTO metadata VALUES (?, ?)",
        [
            ("name", args.name),
            ("format", "png"),
            ("bounds", f"-180,-{MAX_LAT:.7f},180,{MAX_LAT:.7f}"),
            ("minzoom", str(args.min_zoom)),
            ("maxzoom", str(args.max_zoom)),
            ("type", "basemap"),
            (
                "attribution",
                "Made with Natural Earth. Public domain. naturalearthdata.com",
            ),
        ],
    )

    font_path = find_font()
    print(f"font: {font_path or 'Pillow default'}", flush=True)
    for zoom in range(args.min_zoom, args.max_zoom + 1):
        world_px = float(TILE_SIZE << zoom)
        countries, lakes, rivers, places = build_features(args.data_dir, world_px)
        render(zoom, countries, lakes, rivers, places, font_path, db)
        db.commit()

    db.close()
    size = os.path.getsize(args.output)
    print(f"wrote {args.output} ({size / (1024 * 1024):.1f} MiB)", flush=True)


if __name__ == "__main__":
    sys.exit(main())
