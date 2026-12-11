#!/usr/bin/env python3
"""Download the bundled on-device model ("The Survivor") into app/src/main/assets/gguf/.

Usage: python scripts/download_model.py [--out app/src/main/assets/gguf/the-survivor.gguf] [--quiet]

The GGUF is ~1.23 GB, above GitHub's 100 MB file limit for normal git, so it is
published as a GitHub Release asset instead of being committed:
  https://github.com/ManicPanic82/Survival/releases/tag/model-the-survivor-v1
"""

import argparse
from pathlib import Path
from urllib.request import Request, urlopen, urlretrieve

URL = "https://github.com/ManicPanic82/Survival/releases/download/model-the-survivor-v1/the-survivor.gguf"
SHA256 = "1056240a966db54c40063de1ada12ab327cc9eaa5fcc9899256a6b345e56739d"


def sha256_file(path: Path) -> str:
    import hashlib

    h = hashlib.sha256()
    with open(path, "rb") as f:
        for chunk in iter(lambda: f.read(1 << 20), b""):
            h.update(chunk)
    return h.hexdigest()


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--out", default="app/src/main/assets/gguf/the-survivor.gguf")
    ap.add_argument("--quiet", action="store_true")
    args = ap.parse_args()
    dest = Path(args.out)
    dest.parent.mkdir(parents=True, exist_ok=True)
    if dest.exists():
        print(f"exists: {dest}")
        if not args.quiet and SHA256 and sha256_file(dest) != SHA256:
            print("WARN: sha256 mismatch; delete the file and re-run")
            return 1
        return 0
    try:
        # HEAD, not GET: do not download the whole model just to test the URL.
        urlopen(Request(URL, method="HEAD"), timeout=15).close()
    except Exception as e:  # noqa: BLE001
        print(f"WARN: HEAD check failed: {e} (continuing)")
    print(f"downloading {URL} -> {dest}")
    urlretrieve(URL, dest)
    print(f"done: {dest.stat().st_size} bytes")
    actual = sha256_file(dest)
    print(f"sha256: {actual} (expected {SHA256})")
    if actual != SHA256:
        print("ERROR: sha256 mismatch; delete the file and re-run")
        return 1
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
