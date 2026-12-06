#!/usr/bin/env python3
"""Serve synthetic PNG tiles for exercising the in-app map downloader.

Usage:
    python serve_test_tiles.py [--port 8765]

Then, with `adb reverse tcp:8765 tcp:8765`, use this URL template in the app:
    http://127.0.0.1:8765/{z}/{x}/{y}.png

Tiles are generated deterministically per z/x/y so a downloaded archive can be
visually distinguished from other maps. Development utility only.
"""

import argparse
import re
from http.server import BaseHTTPRequestHandler, HTTPServer

from generate_test_mbtiles import make_png, tile_pixel

TILE_PATTERN = re.compile(r"^/(\d+)/(\d+)/(\d+)\.png$")


class TileHandler(BaseHTTPRequestHandler):
    def do_GET(self):  # noqa: N802 - http.server API
        match = TILE_PATTERN.match(self.path)
        if not match:
            self.send_error(404, "expected /z/x/y.png")
            return
        z, x, y = (int(value) for value in match.groups())
        data = make_png(256, 256, tile_pixel(z, x, y))
        self.send_response(200)
        self.send_header("Content-Type", "image/png")
        self.send_header("Content-Length", str(len(data)))
        self.end_headers()
        self.wfile.write(data)

    def log_message(self, fmt, *args):
        print(fmt % args, flush=True)


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--port", type=int, default=8765)
    args = parser.parse_args()
    server = HTTPServer(("127.0.0.1", args.port), TileHandler)
    print(f"serving test tiles on http://127.0.0.1:{args.port}", flush=True)
    server.serve_forever()


if __name__ == "__main__":
    main()
