#!/usr/bin/env python3
"""Generate a small synthetic MBTiles archive for offline map testing.

Usage:
    python generate_test_mbtiles.py OUTPUT.mbtiles [--name NAME]
        [--west W --south S --east E --north N]
        [--min-zoom Z --max-zoom Z]

The archive contains grid-pattern PNG tiles for every XYZ tile that
intersects the bounds, stored in TMS order as the MBTiles spec requires.
It is intended purely for verifying that the app imports and renders
local tile archives; it is not real cartography.
"""

import argparse
import math
import sqlite3
import struct
import zlib


def png_chunk(tag: bytes, data: bytes) -> bytes:
    return (
        struct.pack(">I", len(data))
        + tag
        + data
        + struct.pack(">I", zlib.crc32(tag + data) & 0xFFFFFFFF)
    )


def make_png(width: int, height: int, pixel) -> bytes:
    raw = bytearray()
    for y in range(height):
        raw.append(0)  # filter type: none
        for x in range(width):
            raw.extend(pixel(x, y))
    header = struct.pack(">IIBBBBB", width, height, 8, 2, 0, 0, 0)
    return (
        b"\x89PNG\r\n\x1a\n"
        + png_chunk(b"IHDR", header)
        + png_chunk(b"IDAT", zlib.compress(bytes(raw), 6))
        + png_chunk(b"IEND", b"")
    )


def tile_pixel(z: int, x: int, y: int):
    base = (
        (40 + (z * 37) % 120),
        (90 + (x * 23) % 120),
        (70 + (y * 29) % 120),
    )

    def pixel(px: int, py: int):
        if px % 64 == 0 or py % 64 == 0:
            return (245, 245, 235)  # grid
        if (px + py) % 128 < 3:
            return (200, 60, 40)  # diagonal accent
        if 100 <= px < 156 and 100 <= py < 156:
            # solid center block unique per tile
            return (
                min(255, base[0] + 60),
                min(255, base[1] + 40),
                min(255, base[2] + 80),
            )
        return base

    return pixel


def lon_to_x(lon: float, z: int) -> int:
    return int((lon + 180.0) / 360.0 * (1 << z))


def lat_to_y(lat: float, z: int) -> int:
    lat = max(min(lat, 85.05112878), -85.05112878)
    rad = math.radians(lat)
    return int(
        (1.0 - math.log(math.tan(rad) + 1.0 / math.cos(rad)) / math.pi) / 2.0 * (1 << z)
    )


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("output")
    parser.add_argument("--name", default="Synthetic Test Map")
    parser.add_argument("--west", type=float, default=-0.15)
    parser.add_argument("--south", type=float, default=51.49)
    parser.add_argument("--east", type=float, default=-0.10)
    parser.add_argument("--north", type=float, default=51.52)
    parser.add_argument("--min-zoom", type=int, default=12)
    parser.add_argument("--max-zoom", type=int, default=14)
    args = parser.parse_args()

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
            ("bounds", f"{args.west},{args.south},{args.east},{args.north}"),
            ("minzoom", str(args.min_zoom)),
            ("maxzoom", str(args.max_zoom)),
            ("attribution", "Synthetic test data"),
        ],
    )

    count = 0
    for z in range(args.min_zoom, args.max_zoom + 1):
        for x in range(lon_to_x(args.west, z), lon_to_x(args.east, z) + 1):
            for y in range(lat_to_y(args.north, z), lat_to_y(args.south, z) + 1):
                tms_y = (1 << z) - 1 - y
                data = make_png(256, 256, tile_pixel(z, x, y))
                db.execute("INSERT INTO tiles VALUES (?, ?, ?, ?)", (z, x, tms_y, data))
                count += 1

    db.commit()
    db.close()
    print(f"Wrote {count} tiles to {args.output}")


if __name__ == "__main__":
    main()
