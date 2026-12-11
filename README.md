# Survival

Offline-first Android survival and first-aid assistant. The app combines a reviewed
knowledge library, preparedness tools, offline maps and navigation, and an optional
on-device AI layer built on llama.cpp. Core guidance must stay usable when the model is
missing, slow, or fails.

> This is a development scaffold. It is not a substitute for professional medical care
> or emergency services.

## Features

- Six-section shell: Home, Emergency, AI Assistant, Knowledge, First Aid, Preparedness,
  plus Map & Navigation.
- Room/SQLite knowledge library with full-text search, source catalogue and packaged
  knowledge updates.
- Offline MapLibre maps (bundled world overview MBTiles) with GPS, compass, waypoints
  and GPX track recording.
- Preparedness plans, contacts, supplies and checklists.
- Corpus search over vetted Markdown sources, with optional BGE embeddings through
  llama.cpp (`corpus search` is reachable from Home).
- Dark tactical Compose theme.

## Layout

```
app/                     Android app module (Kotlin + Compose)
  src/main/java/...      data/ (Room, maps, navigation, corpus), native/ (JNI), ui/
  src/main/jni/          CMake + survival_native.cpp (llama.cpp bridge)
  src/main/assets/       corpus.db, maps/*.mbtiles, gguf/
  src/main/res/          icon, strings, theme
  schemas/               exported Room schemas
  src/test/              JVM/Robolectric unit tests
  src/androidTest/       Compose instrumentation smoke test
corpus/                  vetted source texts (*.md) -> corpus.db
scripts/                 prepare/verify corpus, download BGE, chunker tests
eval/                    on-device answer quality / hallucination checks
docs/                    phase acceptance notes
llama.cpp/               git submodule (pinned)
gradle/                  version catalog + wrapper
```

## Prerequisites

- JDK 17+ (the wrapper uses Gradle 8.13)
- Android SDK 36, NDK, CMake 3.22.1
- Python 3.10+ for the corpus scripts

## Build and test

```powershell
git submodule update --init llama.cpp      # native build needs it

.\gradlew.bat :app:testDebugUnitTest        # JVM + Robolectric tests
.\gradlew.bat :app:assembleDebug            # APK
.\gradlew.bat :app:installDebug             # to a connected device
.\gradlew.bat :app:lintDebug                # Android lint
python -m unittest scripts/test_prepare_corpus.py
```

## Corpus pipeline

Add vetted Markdown texts to `corpus/` (see `corpus/README.md` for sourcing rules), then:

```powershell
python scripts/prepare_corpus.py   # writes app/src/main/assets/corpus.db
python scripts/verify_db.py
```

Without sources the app still builds and runs with an empty corpus. Semantic search
also needs `models/bge-small-en-v1.5.Q8_0.gguf` (see `scripts/download_bge.py`); without
it search falls back to keyword-only.

## Notes

- `minSdk` is 29 because the map/navigation stack requires Android 10+.
- The assistant model is bundled as an asset and warmed at startup; the debug APK is ~1.4 GB.
- The corpus DB is read-only at runtime and copied to app files on first launch.
- Search runs off the main thread with a 150 ms debounce.
- Native inference ships two libraries: the baseline `libsurvival_native.so` and an
  arm64 `libsurvival_native_dp.so` built with dot-product kernels. `NativeLib` reads
  `/proc/cpuinfo` (`asimddp`/`dotprod`) and only loads the fast variant when the CPU
  supports it, falling back to the baseline otherwise. The fast variant is built by the
  `buildDotprodNative` Gradle task (static llama.cpp, no SONAME clashes).
- `llama.cpp` is a pinned submodule; do not edit it here.
