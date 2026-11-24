# Phase 1 Acceptance — Foundations + search-only

Gate: **app builds, Home screen shows keyword search results; prepare script works; verify script passes.**

## On Windows (run after scaffold)

```powershell
# 0) adb workspace (if not already):
C:\Android\Sdk\platform-tools\adb.bat start-server

# 1) prepare corpus (expect: OK + 0 chunks warning when sources absent)
python scripts/prepare_corpus.py

# 2) verify corpus DB
python scripts/verify_db.py

# 3) unit tests (KeywordIndex on JVM)
cd app
../gradlew testDebugUnitTest --tests "com.richard.survival.data.*"
cd ..

# 4) assemble
gradlew :app:assembleDebug
```

## Device validation (manual; no emulator on this machine)

- `adb connect <device>` (physical phone)
- `gradlew :app:installDebug`
- Open app → see Home screen with search bar
- Type "boiling water" (after Phase 2 corpus has entries; now returns nothing)
- Expected: app opens, no crashes; logcat shows `SurvivalApp: corpus loaded: N chunks` (check `Search-configurations`: zero corpus OK)

## Phase 1 success = all green above. Phase 2 = vector hybrid adds bge-small + `VectorStore` + `HybridSearch.fusedScore` and `search` returns hits for semantic-only queries.

## Known limitations to document in README

- Keyword search only — vector search (Phase 2), LLM chat (Phase 3), checklists (Phase 4).
- `DatabaseRepo` uses stock `android.database.sqlite.SQLiteDatabase`; FTS5 used in Phase 2 when corpus.db is migrated to the FTS5 schema.
