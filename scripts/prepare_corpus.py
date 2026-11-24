#!/usr/bin/env python3
"""Prepare app/src/main/assets/corpus.db from corpus/*.md sources.

Usage:
    python scripts/prepare_corpus.py [--out app/src/main/assets/corpus.db]

Chunking rules (see corpus/README.md for sourcing requirements):
  - one chunk per source paragraph (or ~450-char groups when a single paragraph is huge)
  - title = first non-empty line of the chunk, truncated to 80 chars
  - ids are AUTOINCREMENT and ordered by source name then original order
  - meta table gets: corpus_files, corpus_files_sha256, corpus_chunk_count

If no sources exist, we create an empty-but-valid DB and warn — the app then runs
with an empty corpus (see PHASE1.md: "corpus missing" symptom).
"""

import argparse
import datetime
import hashlib
import sqlite3
import sys
from pathlib import Path

DEFAULT_OUT = "app/src/main/assets/corpus.db"
MAX_BODY = 450


def chunk_text(text: str, max_body: int = MAX_BODY, overlap: int = 50) -> list[str]:
    paras = [p.strip() for p in text.split("\n\n") if p.strip()]
    chunks: list[str] = []
    current = ""
    for p in paras:
        if current and (
            len(current) + 1 + len(p) > max_body
            or len(current) > 0
            and p.startswith("#")
        ):
            # flush when we'd exceed target, or when a new heading appears (and we already have something)
            chunks.append(current.strip())
            keep = current[-(overlap - 1) :] if overlap > 1 else ""
            current = (keep + " " + p).strip()
        else:
            current = (current + " " + p).strip()
        if len(current) >= max_body:
            chunks.append(current.strip())
            current = ""
    if current.strip():
        chunks.append(current.strip())
    return [c for c in chunks if c.strip()]


def title_of(chunk: str) -> str:
    for line in chunk.splitlines():
        t = line.strip()
        if t:
            return t[:80].rstrip() + ("…" if len(t) > 80 else "")
    return "Untitled"


def sha256_hex(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--out", default=DEFAULT_OUT)
    args = ap.parse_args()

    srcs = sorted(p for p in Path("corpus").glob("*.md") if p.suffix.lower() == ".md")
    srcs = [s for s in srcs if s.name.lower() not in ("readme.md", "license.txt")]

    out_dir = Path(args.out).parent
    if str(out_dir) and str(out_dir) != ".":
        out_dir.mkdir(parents=True, exist_ok=True)

    db = sqlite3.connect(args.out)
    db.execute(
        "CREATE TABLE IF NOT EXISTS chunks("
        "id INTEGER PRIMARY KEY AUTOINCREMENT, "
        "source TEXT NOT NULL, title TEXT NOT NULL, body TEXT NOT NULL)"
    )
    db.execute(
        "CREATE TABLE IF NOT EXISTS meta(key TEXT PRIMARY KEY, value TEXT NOT NULL)"
    )
    db.execute("DELETE FROM chunks")
    db.execute("DELETE FROM meta")

    total = 0
    hashes = []
    for md in srcs:
        raw = md.read_bytes()
        hashes.append(f"{md.name}:{sha256_hex(raw)[:16]}")
        text = raw.decode("utf-8-sig", errors="replace")
        source = md.stem
        for body in chunk_text(text):
            title = title_of(body)
            cur = db.execute(
                "INSERT INTO chunks(source, title, body) VALUES (?,?,?)",
                (source, title, body),
            )
            total += 1
            assert cur.lastrowid is not None

    db.executemany(
        "INSERT INTO meta(key, value) VALUES (?,?)",
        [
            (
                "prepped_at",
                datetime.datetime.utcnow().isoformat(timespec="seconds") + "Z",
            ),
            ("chunk_count", str(total)),
            ("corpus_files", ",".join(s.name for s in srcs)),
            ("corpus_files_sha256", ";".join(hashes)),
            ("schema_version", "1"),
        ],
    )
    db.commit()
    db.close()
    print(f"OK: {args.out} — {total} chunks from {len(srcs)} sources")
    if not srcs:
        print(
            "NOTE: no corpus/*.md sources found; DB is empty. Add vetted texts per corpus/README.md.",
            file=sys.stderr,
        )
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
