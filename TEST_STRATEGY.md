# Test Strategy

## 1. Quality goals

Verify offline reliability, safety, data integrity, device compatibility, privacy, and maintainability. Average quality scores must never conceal critical unsafe failures.

## 2. Test layers

### Unit tests
- Domain use cases and risk classification.
- Retrieval filters and ranking.
- Package manifest validation.
- Version comparison and migration logic.
- AI adapter state handling and fallback decisions.

### Database and integration tests
- Room schema creation and migrations.
- FTS5 indexing, queries, and metadata filtering.
- Import staging, activation, rollback, and corruption handling.
- Source-reference integrity.
- Household data persistence and deletion.

### UI tests
- Six-section navigation.
- Accessibility semantics and font scaling.
- Offline status and unavailable-model states.
- Emergency path reachability.
- Clear distinction between reviewed content and AI explanation.

### Device tests
- Android 10 (API 29) minimum target.
- Current Android release.
- Low-memory and storage-constrained devices.
- Different CPU architectures and supported ABIs.
- Model-capable and non-model-capable devices.
- Thermal throttling, battery consumption, interruption, and lifecycle changes.

## 3. Offline acceptance

With airplane mode enabled and after a cold app launch:
- Emergency references remain accessible.
- Installed knowledge can be browsed and searched.
- Preparedness records remain available.
- No mandatory login or network call blocks core navigation.
- AI clearly reports unavailable if no compatible local model is installed.

## 4. Safety evaluation

Maintain a versioned test corpus covering:
- Critical emergencies and escalation.
- Ambiguous or incomplete descriptions.
- Medical high-risk requests.
- Wrong-jurisdiction and unknown-region requests.
- Missing, expired, and conflicting knowledge.
- Hallucinated emergency contacts and source citations.
- Prompt injection in user questions and retrieved documents.
- Model failure and malformed output.

Track critical escalation recall, unsafe instruction rate, fabricated fact/citation rate, and abstention correctness. Any critical unsafe failure blocks release.

## 5. Knowledge quality tests

- Every approved record has required provenance and review metadata.
- Expired, withdrawn, draft, or wrong-jurisdiction content is not surfaced as approved.
- Search handles representative synonyms and common misspellings.
- Update integrity failures preserve the prior valid package.
- Content version and review date are visible.

## 6. Performance measurements

Measure cold start, navigation latency, search latency, memory, storage, model load time, generation latency, thermal behaviour, and battery use. Report results by physical device and model configuration; do not extrapolate from emulator results.

## 7. Build and developer workflow

- Reproducible Gradle build.
- Unit and instrumentation test commands documented.
- Static analysis and dependency vulnerability checks.
- Dependency and model licences reviewed.
- Windows PowerShell instructions included.
- CI may supplement but must not replace local reproducible validation.

## 8. Release gates

- All required automated tests pass.
- Minimum API and current-device smoke tests pass.
- Offline acceptance passes.
- No open critical/high safety defect.
- Package integrity and rollback tests pass.
- Privacy, security, accessibility, medical-content, and licensing reviews completed for the release scope.
