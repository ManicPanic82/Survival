# Architecture Specification

**Status:** Proposed baseline; implementation choices remain subject to prototype validation.

## 1. Architectural goals

- Offline-first operation on Android 10 (API 29)+.
- Separation between user interface, domain logic, knowledge, AI inference, and safety policy.
- Deterministic emergency-reference path independent of generative AI.
- Replaceable model runtime and model packages.
- Versioned, integrity-checked knowledge updates.
- Testable boundaries and minimal permissions.

## 2. Proposed module boundaries

```text
:app
:core:common
:core:database
:core:designsystem
:core:security
:feature:home
:feature:emergency
:feature:assistant
:feature:knowledge
:feature:firstaid
:feature:preparedness
:domain:knowledge
:domain:safety
:domain:assistant
:data:knowledge
:data:regional
:ai:api
:ai:runtime
:updates
```

Start with a pragmatic Gradle module layout. Split modules only where ownership, build time, or test isolation benefits justify it; avoid premature fragmentation.

## 3. Layer responsibilities

### Presentation
Jetpack Compose screens, navigation, accessibility semantics, and view state. UI must not call model-native APIs or SQL directly.

### Domain
Use cases and policy orchestration. Owns emergency flow, retrieval orchestration, risk classification interfaces, and preparedness workflows.

### Data
Room/SQLite repositories, FTS5 search, package manifests, source metadata, and regional datasets.

### AI abstraction
A stable inference interface for model loading, capability reporting, token generation, cancellation, and resource release. Runtime-specific implementation is isolated behind this boundary.

### Safety
Deterministic policy checks and escalation decisions. The safety layer must be able to return reviewed content without invoking AI.

### Updates
Downloads optional packages, validates signatures/hashes/schema/version, stages content, and atomically activates a valid package while retaining a last-known-good version.

## 4. Local persistence

- Room over SQLite for structured application data.
- FTS5 for initial full-text knowledge search; confirm the selected Android SQLite/Room integration and migration strategy in a prototype.
- Separate user data from signed/public knowledge package data.
- Store package manifest, version, locale, jurisdiction, source catalogue, review dates, and integrity metadata.
- Sensitive household data must be minimised and protected; do not log it.

## 5. AI request flow

1. Receive user question.
2. Determine whether the request appears urgent or high-risk.
3. Apply deterministic emergency escalation rules.
4. Retrieve relevant, eligible knowledge records by topic, jurisdiction, language, and review status.
5. Construct a constrained model context from retrieved evidence.
6. Generate an explanation using the local inference adapter.
7. Validate output for required safety wording, source alignment, and unsupported claims.
8. Present source records and uncertainty.
9. If model inference or validation fails, fall back to reviewed knowledge and emergency guidance.

A generative model must not invent citations, emergency contacts, regional rules, or medical instructions.

## 6. Model runtime

Initial candidate: GGUF with llama.cpp Android integration. This is not yet a final dependency. Benchmark alternative runtimes and model formats against representative physical devices before locking the interface to runtime-specific assumptions.

Runtime adapter responsibilities:
- Device capability and memory preflight.
- Model file verification.
- Controlled model load/unload.
- Context and thread configuration within device limits.
- Generation cancellation and lifecycle cleanup.
- Clear failure reporting and fallback.

## 7. Regionalisation

Regional pack metadata must include country/region identifiers, language, source authority, version, publication date, review date, and applicability. Location permission is optional. Users must be able to choose a region manually. Never infer a precise location when it is unavailable or denied.

## 8. Security and privacy

- No account required for core functionality.
- Use Android Keystore-backed encryption for sensitive local records where appropriate.
- Request permissions only when a feature needs them.
- Do not transmit private household records as part of package update requests.
- Treat downloaded content and model files as untrusted until integrity and provenance checks pass.
- Avoid secrets and personal data in logs, analytics, crash reports, or prompts sent to external services.

## 9. Architectural decisions still requiring prototypes

- Exact Room/FTS5 integration and migration behaviour on API 29.
- Minimum RAM/storage thresholds for each model profile.
- llama.cpp build/ABI and device acceleration compatibility.
- Model licensing and redistribution terms.
- Signed package format and key-rotation process.
- Retrieval ranking quality across spelling, synonyms, and multilingual content.
