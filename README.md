# Survival AI

An offline-first Android survival and emergency guidance application for a public, international audience.

## Product direction

Survival AI helps people prepare for, respond to, and recover from emergencies. Its core experience must remain useful without an internet connection.

The product combines three independent layers:

1. **Verified knowledge:** locally available, reviewed guidance with source, jurisdiction, review date, and review status.
2. **Local AI assistance:** an on-device language model that interprets questions and explains relevant knowledge.
3. **Safety controls:** risk classification, emergency escalation, and safeguards against unsupported or unsafe advice.

The AI is an assistant, not an authority on life-critical decisions. Essential emergency guidance must remain available if model inference fails.

## Initial application scope

Six primary areas:

- Home and offline status
- Emergency guidance
- AI Assistant
- Offline Knowledge Library
- First Aid
- Preparedness (plans, contacts, supplies, and checklists)

Initial knowledge domains include medical first aid, water and sanitation, food safety, shelter, fire safety, navigation, weather hazards, personal safety, communications, and emergency preparedness.

The initial content release is English with UK-reviewed material. The architecture should support additional countries and languages, but coverage must not be claimed until local content has been reviewed.

## Technical direction

- Native Android, Kotlin, and Jetpack Compose
- Minimum Android version: Android 10 (API 29)
- Room / SQLite for local structured data
- SQLite FTS5 for initial offline full-text search
- Pluggable on-device inference runtime
- GGUF and llama.cpp are candidates, subject to device compatibility and performance testing
- Downloadable, versioned model and knowledge packages
- Core offline functionality must not require an account

Device capability detection must allow graceful degradation. Lower-end devices must retain access to the knowledge library and emergency tools even when local AI inference is unavailable.

## Safety and content requirements

- Life-threatening situations must prioritise contacting the appropriate local emergency service.
- Emergency numbers must come from verified regional data, never be guessed by the model.
- Safety-critical medical content requires qualified review.
- Guidance must identify its source, jurisdiction, review date, and review status.
- Uncertainty and limitations must be communicated clearly.
- Updates must be validated before replacing working offline content.
- A failed update must not destroy the last known-good local package.
- Emergency guidance must not depend on successful AI inference.

## Planned repository layout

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

This is a target structure, not a claim that every component has already been implemented.

## Development principles

- Preserve the agreed product scope; document material scope changes.
- Develop on feature branches and keep `main` as the stable baseline.
- Do not merge implementation changes into `main` without explicit review and approval.
- Prefer small, testable milestones with clear acceptance criteria.
- Test on BlueStacks for early UI/functional checks, then physical Android devices across capability tiers.
- Do not distribute model or knowledge packages until provenance, licensing, integrity, and safety review are addressed.

## Current status

Milestone 2 Android foundation scaffold is committed on `feature/android-foundation`. The project includes a Compose application shell, six-section navigation, connectivity status, Room schema/DAO foundations, and initial tests.

**Build and emulator validation are still pending.** See [android/README.md](android/README.md) for Windows setup and BlueStacks instructions.
