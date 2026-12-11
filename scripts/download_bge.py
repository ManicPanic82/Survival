#!/usr/bin/env python3
"""Download the bge-small-en-v1.5 GGUF to app/src/main/assets/models/.

Usage: python scripts/download_bge.py [--out app/src/main/assets/models/bge-small-en-v1.5.Q8_0.gguf] [--quiet]

Sources (verify at ship time):
  - CompendiumLabs/bge-small-en-v1.5-gguf  (community GGUF mirror)
"""

import argparse
from pathlib import Path
from urllib.request import Request, urlopen, urlretrieve

URL = "https://huggingface.co/CompendiumLabs/bge-small-en-v1.5-gguf/resolve/main/bge-small-en-v1.5-q8_0.gguf"
SHA256 = ""  # fill in after first download; enforced when set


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
        # HEAD, not GET: the old check downloaded the whole model just to test the URL.
        urlopen(Request(URL, method="HEAD"), timeout=15).close()
    except Exception as e:  # noqa: BLE001
        print(f"WARN: HEAD check failed: {e} (continuing)")
    if dest.exists():
        print(f"exists: {dest}")
        if not args.quiet and SHA256 and sha256_file(dest) != SHA256:
            print("WARN: sha256 mismatch; delete the file and re-run")
            return 1
        return 0
    print(f"downloading {URL} -> {dest}")
    urlretrieve(URL, dest)
    print(f"done: {dest.stat().st_size} bytes")
    if SHA256:
        actual = sha256_file(dest)
        print(f"sha256: {actual} (expected {SHA256})")
        if actual != SHA256:
            return 1
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
