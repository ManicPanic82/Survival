# Development Roadmap

## Product constraints

- Public Android application, Android 10 (API 29)+.
- Offline-first core experience.
- Six areas: Home, Emergency, AI Assistant, Knowledge, First Aid, Preparedness.
- Local Qwen-based AI is the initial direction, with Qwen3.5-2B as a candidate.
- Verified knowledge and deterministic safety controls are independent of AI.
- Initial content target: English and UK-reviewed material.
- Feature branches for implementation; no merge to `main` without explicit approval.

## Milestone 1 — Product specification and architecture

**Status:** Baseline documents established.

Deliverables:
- Product, architecture, AI, knowledge, safety, roadmap, and test specifications.
- Explicit open-decision register.
- Acceptance criteria for the Android foundation.

Exit criteria:
- Scope and non-goals documented.
- Module boundaries and offline/fallback behaviour documented.
- Safety invariants documented.
- No unresolved decision blocks a minimal Android shell.

## Milestone 2 — Android foundation

**Status:** Initial scaffold committed; build and BlueStacks validation pending.

Committed foundation:
- Gradle/Kotlin Android project targeting API 29+.
- Jetpack Compose application shell and six-section navigation.
- Initial design theme and Home dashboard.
- Online/offline connectivity indicator.
- Room database entity, DAO, and database foundation.
- Unit tests for section definitions and Compose smoke tests.
- Windows/PowerShell and BlueStacks setup instructions.
- Gradle wrapper bootstrap script with SHA-256 verification.

Remaining exit criteria:
- Generate and commit the Gradle wrapper.
- Debug APK builds reproducibly.
- App installs and launches on BlueStacks.
- Navigation works with network disabled.
- Automated unit and instrumented smoke tests pass.
- No model dependency is required to launch.

## Milestone 3 — Knowledge engine

Deliverables:
- Knowledge schema and source catalogue.
- SQLite/Room persistence and FTS5 search prototype.
- Sample non-critical reviewed-content fixtures.
- Package manifest, integrity validation, staged import, rollback.
- Source and freshness UI.

Exit criteria:
- Search and read work in airplane mode.
- Invalid update cannot replace last-known-good data.
- Draft/expired/inapplicable content is excluded from approved results.

## Milestone 4 — Local AI integration

Deliverables:
- Inference adapter and capability reporting.
- Model download/import and integrity verification.
- Device-tier profiling.
- Retrieval-grounded assistant prototype.
- No-AI fallback behaviour.

Exit criteria:
- Compatible device can run a validated local model.
- Unsupported device retains all non-AI core features.
- Model load/generation failure does not crash or disable emergency references.

## Milestone 5 — Knowledge and training pipeline

Deliverables:
- Source acquisition and provenance workflow.
- Reviewed scenario dataset and coverage matrix.
- Train/validation/test split with leakage controls.
- Baseline evaluation and candidate fine-tuning experiments.

Exit criteria:
- Dataset provenance and licensing recorded.
- Model candidates evaluated against frozen tests.
- No critical safety regression.

## Milestone 6 — Safety engine

Deliverables:
- Risk classification and deterministic escalation.
- Emergency regional data model.
- Grounding/output validation.
- Adversarial and critical-scenario suite.

Exit criteria:
- Critical scenarios meet pre-agreed escalation criteria.
- No fabricated emergency data in release suite.
- Reviewed fallback works without AI.

## Milestone 7 — Preparedness tools

Deliverables:
- Household plans, contacts, supplies, checklists.
- Local privacy protections and export/delete controls.
- Accessibility and usability testing.

## Milestone 8 — Public release preparation

Deliverables:
- Physical-device compatibility matrix.
- Security, privacy, accessibility, content, and licensing reviews.
- Regional content governance.
- Crash/thermal/battery/performance testing.
- Store listing, support, update and incident-response plans.

No worldwide support claim until regional content and emergency information have been reviewed for each supported jurisdiction.
