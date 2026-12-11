# Survival AI

An offline-first Android survival and emergency guidance application for a public, international audience.

> This is a development scaffold. It is not a substitute for professional medical care
> or emergency services.

## Product direction

Survival AI is designed to help people prepare for, respond to, and recover from emergencies. Its core experience must remain useful without an internet connection.

The application combines three independent layers:

1. **Verified knowledge** — locally available, reviewed guidance with source, jurisdiction, review date, and review status.
2. **Local AI assistance** — an on-device language model that interprets questions and explains relevant knowledge.
3. **Safety controls** — risk classification, emergency escalation, and safeguards against unsupported or unsafe advice.

The AI is an assistant, not an authority on life-critical decisions. Essential emergency guidance must remain available if model inference fails.

## Initial product scope

The initial application has six primary areas:

- Home and offline status
- Emergency guidance
- AI Assistant
- Offline Knowledge Library
- First Aid
- Preparedness (plans, contacts, supplies, and checklists)

Initial knowledge domains include medical first aid, water and sanitation, food safety, shelter, fire safety, navigation, weather hazards, personal safety, communications, and emergency preparedness.

The initial content release is English with UK-reviewed material. The architecture should support additional countries and languages, but coverage must not be claimed until local content has been reviewed.

## Technical direction

- Native Android application
- Kotlin and Jetpack Compose
- Minimum Android version: Android 10 (API 29)
- Room / SQLite for local structured data
- SQLite FTS5 for initial offline full-text search
- Pluggable on-device inference runtime
- GGUF and llama.cpp are candidates, subject to device compatibility and performance testing
- Downloadable, versioned model and knowledge packages
- Core offline functionality must not require an account

Device capability detection must allow the application to degrade gracefully. Lower-end devices must retain access to the knowledge library and emergency tools even when local AI inference is unavailable.

## Safety and content requirements

- Life-threatening situations must prioritise contacting the appropriate local emergency service.
- Emergency numbers must be sourced from verified regional data, never guessed by the model.
- Safety-critical medical content requires qualified review.
- Guidance must identify its source, jurisdiction, review date, and review status.
- Uncertainty and limitations must be communicated clearly.
- Updates must be validated before replacing working offline content.
- A failed update must not destroy the last known-good local package.
- Emergency guidance must not depend on successful AI inference.

## Repository layout (planned)

```text
/
├── README.md
├── PRODUCT_SPEC.md
├── ARCHITECTURE.md
├── AI_SPECIFICATION.md
├── KNOWLEDGE_SPECIFICATION.md
├── SAFETY_SPECIFICATION.md
├── ROADMAP.md
├── TEST_STRATEGY.md
├── android/
├── ai/
├── knowledge/
└── docs/
```

The planned layout is a target structure, not a claim that these components have already been implemented.

## Development principles

- Preserve the agreed product scope and document material scope changes.
- Develop on feature branches; keep `main` as the stable baseline.
- Do not merge or push implementation changes to `main` without explicit review and approval.
- Prefer small, testable milestones with clear acceptance criteria.
- Test on physical Android devices across capability tiers.
- Do not distribute model or knowledge packages until provenance, licensing, integrity, and safety review are addressed.

## Current status

Repository initialised. The Android app implementation is developed on feature branches; see `feature/survival-app` and `feature/android-foundation`.

## Android app implementation

Offline-first Android survival and first-aid assistant. The app combines a reviewed
knowledge library, preparedness tools, offline maps and navigation, and an optional
on-device AI layer built on llama.cpp. Core guidance must stay usable when the model is
missing, slow, or fails.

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
