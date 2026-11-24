#!/usr/bin/env python3
"""Download the bge-small-en-v1.5 GGUF to app/src/main/assets/models/.

Usage: python scripts/download_bge.py [--out app/src/main/assets/models/bge-small-en-v1.5.Q8_0.gguf] [--quiet]

Sources (verify at ship time):
  - CompendiumLabs/bge-small-en-v1.5-gguf  (community GGUF mirrors)
"""

import argparse
import sys
from pathlib import Path
from urllib.request import urlretrieve, urlopen

URL = "https://huggingface.co/CompendiumLabs/bge-small-en-v1.5-gguf/resolve/main/bge-small-en-v1.5-q8_0.gguf"
SHA256 = ""  # fill in after first download; enforce with scripts/verify_model.py


def sha256_file(path: Path) -> str:
    import hashlib

    h = hashlib.sha256()
    with open(path, "rb") as f:
        for chunk in iter(lambda: f.read(1 << 20), b""):
            h.update(chunk)
    return h.hexdigest()


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument(
        "--out", default="app/src/main/assets/models/bge-small-en-v1.5.Q8_0.gguf"
    )
    ap.add_argument("--quiet", action="store_true")
    args = ap.parse_args()
    dest = Path(args.out)
    dest.parent.mkdir(parents=True, exist_ok=True)
    try:
        urlopen(URL, timeout=15)
    except Exception as e:  # noqa: BLE001
        print(f"WARN: HEAD check failed: {e} (continuing)")
    if dest.exists():
        print(f"exists: {dest}")
        if not args.quiet and SHA256:
            if sha256_file(dest) != SHA256:
                print("WARN: sha256 mismatch; run without SHA256 override")
                return 1
        return 0
    print(f"downloading {URL} -> {dest}")
    urlretrieve(URL, dest)
    print(f"done: {dest.stat().st_size} bytes")
    if SHA256:
        print(f"sha256: {sha256_file(dest)} (expected {SHA256})")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
