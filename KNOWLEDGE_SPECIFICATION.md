# Knowledge Specification

## 1. Purpose

Define a structured, searchable, offline knowledge library that provides reviewed source material independently of generative AI.

## 2. Initial domains

1. Medical first aid
2. Water collection, treatment, storage, and sanitation
3. Food safety, storage, and nutrition
4. Shelter, heating, cooling, and utilities
5. Fire safety and safe cooking
6. Navigation and orientation
7. Weather hazards and environmental emergencies
8. Personal safety and hazard awareness
9. Emergency communications and signalling
10. Preparedness, evacuation, and recovery

## 3. Record structure

Proposed fields:

| Field | Meaning |
|---|---|
| id | Stable unique record identifier |
| category | Primary knowledge domain |
| topic | More specific subject |
| scenario | Situation the record addresses |
| question | Example user question or search phrase |
| answer | Reviewed guidance or approved summary |
| priority | Normal, urgent, or critical |
| warnings | Important limitations and hazards |
| escalation | When to contact emergency/professional help |
| source_id | Reference to source catalogue |
| source_url | Canonical source location where available |
| source_title | Human-readable source title |
| jurisdiction | Country/region where guidance applies |
| language | Content language |
| published_at | Source publication date if known |
| reviewed_at | Date content was reviewed |
| review_due | Next review date or review interval |
| review_status | Draft, pending review, approved, expired, withdrawn |
| reviewer_role | Required reviewer qualification/role |
| version | Content record version |

Do not publish a record with missing provenance or required review status. High-risk medical content requires suitably qualified review.

## 4. Source governance

Prioritise authoritative sources for the relevant jurisdiction, such as recognised emergency services, national health bodies, public-health agencies, meteorological agencies, water/environment authorities, and food-safety regulators.

Potential UK source families include NHS, British Red Cross, St John Ambulance, Met Office, Environment Agency, UK Health Security Agency, and Food Standards Agency. Inclusion in this list is not blanket approval; each source and specific item must be assessed for relevance, currency, and permitted reuse.

Record source terms, copyright/licence, retrieval date, and attribution requirements. Do not assume public accessibility means content can be redistributed.

## 5. Review workflow

1. Identify a user need and target jurisdiction.
2. Locate authoritative sources.
3. Record source provenance and reuse conditions.
4. Draft a concise, plain-language knowledge record.
5. Review technical accuracy and safety risk.
6. Obtain qualified specialist review where required.
7. Approve, version, and package.
8. Schedule review and withdraw outdated guidance promptly.

## 6. Search

Initial search: Room `@Fts4` (`contentEntity = KnowledgeEntity`) with metadata filters for category, jurisdiction, language, and approval status, chosen for guaranteed Android 10 (API 29)+ compatibility and compile-time SQL verification (FTS5 remains an optional future upgrade if custom ranking is required). Search results must rank approved and applicable records above pending or inapplicable records; drafts must not be exposed as approved guidance.

Evaluate synonyms, spelling errors, abbreviations, and natural-language phrasing. Consider embeddings only if measured search quality warrants their storage and compute costs.

## 7. Package format and updates

Each package needs a manifest containing package ID, schema version, content version, locale, jurisdiction, creation time, source catalogue, review metadata, file hashes, and signing information.

Download to staging, validate signature/integrity/schema, run migrations or import checks, then atomically activate. Keep the previous valid package until the new package is confirmed. Failed updates must leave the existing offline library usable.

## 8. Initial dataset target

Approximately 300 reviewed scenarios was the original planning target. Coverage, source quality, and review quality take precedence over reaching a numeric target. Track coverage gaps and high-risk scenario omissions explicitly.
