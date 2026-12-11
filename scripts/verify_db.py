#!/usr/bin/env python3
"""Verify a prepared corpus DB (e.g. app/src/main/assets/corpus.db).

Usage: python scripts/verify_db.py [path]
"""

import sqlite3
import sys

DEFAULT_PATH = "app/src/main/assets/corpus.db"


def main() -> int:
    p = sys.argv[1] if len(sys.argv) > 1 else DEFAULT_PATH
    failures = []
    try:
        db = sqlite3.connect(p)
        print(f"verify: {p}")
        print("integrity_check:", db.execute("PRAGMA integrity_check").fetchone()[0])
        n = db.execute("SELECT COUNT(*) FROM chunks").fetchone()[0]
        print(f"chunk_count: {n}")
        for row in db.execute(
            "SELECT source, COUNT(*), MIN(id), MAX(id) FROM chunks GROUP BY source ORDER BY source"
        ):
            print(f"  source={row[0]} count={row[1]} id_range=[{row[2]},{row[3]}]")
        meta = dict(db.execute("SELECT key, value FROM meta ORDER BY key"))
        print("meta:", meta)
        if n == 0:
            print(
                "WARN: corpus is empty (fine for Phase 1 dev builds; check sources for Phase 2/3)"
            )
        empties = db.execute(
            "SELECT COUNT(*) FROM chunks WHERE TRIM(body) = '' OR TRIM(title) = ''"
        ).fetchone()[0]
        if empties:
            failures.append(f"{empties} chunks have empty title/body")
        if "chunk_count" in meta and int(meta["chunk_count"]) != n:
            failures.append(
                f"meta chunk_count={meta['chunk_count']} does not match rows={n}"
            )
        if n and "corpus_files" not in meta:
            failures.append("meta is missing corpus_files")
        db.close()
        if failures:
            print("FAIL: " + "; ".join(failures))
            return 1
        print("OK")
        return 0
    except Exception as e:  # noqa: BLE001
        print(f"FAIL: {e}")
        return 1


if __name__ == "__main__":
    sys.exit(main())
