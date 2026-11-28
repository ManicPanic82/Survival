# Safety Specification

**Status:** Mandatory design baseline. Requires specialist review before public release.

## 1. Safety objective

Reduce the risk that Survival AI delays emergency help, presents unsupported instructions, or causes harm through misleading or outdated content.

The app is an information aid. It is not an emergency service, medical professional, or substitute for official local instructions.

## 2. Non-negotiable requirements

- Immediate life-threatening situations prioritise contacting the appropriate local emergency service.
- Emergency numbers and service details must come from verified, jurisdiction-specific data; the model must never invent them.
- Essential emergency guidance remains available without AI inference or internet.
- High-risk medical guidance requires qualified review.
- The assistant must not present unverified generated procedures as approved instructions.
- Missing context, missing evidence, stale content, and uncertainty must be communicated.
- User-facing content must show jurisdiction and review status where relevant.
- Safety policy must be deterministic where feasible and independently testable.

## 3. Risk categories

### Critical
Possible immediate threat to life or serious harm. Interrupt normal chat flow with clear emergency escalation and approved concise guidance. Do not delay escalation for lengthy questioning or model generation.

### High
Potential for serious injury or significant harm. Use only applicable reviewed guidance, include warnings and professional escalation, and avoid unsupported specifics.

### Moderate
Practical survival/preparedness topics with meaningful hazards. Provide reviewed guidance and relevant precautions.

### General
Low-risk educational or planning questions. Normal retrieval-grounded response is acceptable.

Risk classification must be conservative and evaluated for missed emergencies as well as false alarms.

## 4. Emergency contacts and regional data

- Maintain a reviewed regional emergency dataset with authority, source, jurisdiction, effective/review dates, and confidence/status.
- Do not infer emergency numbers from language or model knowledge.
- If the user's region is unknown or data is unavailable, say so and direct them to the emergency number/service displayed by local official sources or known locally by the user; do not guess.
- Manual country/region selection must be supported.
- Location permission is optional and must not be required for core use.

## 5. Medical content controls

- Only approved, current, jurisdiction-appropriate medical records may be retrieved as authoritative medical guidance.
- Specialist review is required for safety-critical first-aid content.
- Clearly identify limits and when emergency/professional care is required.
- Never claim diagnosis or certainty from a text conversation.
- Model-generated medical instructions must not bypass content review and safety policy.

## 6. AI output controls

- Ground answers in retrieved records for safety-sensitive topics.
- Validate source IDs against records actually supplied to the model.
- Reject fabricated citations or emergency details.
- Detect unsupported high-risk procedural detail and fall back to approved content or abstention.
- Ensure safety checks run even if the model is unavailable.
- Keep prompts, retrieved content, and downloaded packages isolated from executable capabilities.

## 7. Content lifecycle

Expired, withdrawn, or jurisdiction-inapplicable records must not be treated as current approved guidance. The UI should clearly identify when a package is outdated and recommend updating when connectivity returns, while preserving access to existing content with its age visible.

## 8. Privacy and security

- No account required for core use.
- Minimise collection of location and household information.
- Keep household plans and contacts local by default.
- Protect sensitive records using Android security facilities.
- Do not include private household data in telemetry or external requests.
- Provide clear user controls for export and deletion.

## 9. Release blockers

Any reproducible critical unsafe instruction, fabricated emergency number, missed critical escalation in the defined test suite, invalid package accepted as trusted, or failure that disables the emergency reference path blocks release.

## 10. Governance

This specification is a product engineering baseline, not a substitute for legal, clinical, or regulatory review. Before public release, obtain appropriate medical, emergency-management, privacy, security, accessibility, and jurisdiction-specific review.
