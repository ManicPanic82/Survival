# Checklists — human-reviewed first-aid & emergency checklists

The app reads pre-written checklists from `assets/checklists/*.json`. These are
the trusted safety core — they are NOT generated on the fly (docs/PHASE1.md + full
design doc).

## Review process (who + when)

1. A *safety editor* (human with a first-aid/cpr/wound-care background) reviews each
   checklist against their source of truth (e.g., FM 21-76, Red Cross, Red Crescent,
   WHO, community-based health manuals, latest signals-field-manual revisions).
2. A *licenses editor* signs off: every checklist states its source, edition/date,
   copyright status, and the license file in `../corpus/LICENSE.txt` covers reuse
   (public domain, CC BY-BY-NC with stored attribution, etc.).
3. Any subsequent update = source+license review again; bump `"id": "slug-v2"`.

## Checklist JSON format

```json
{
  "id": "bleeding-v1",
  "title": "Severe Bleeding — Emergency Response",
  "source": "FM 21-76 §5.2 (Arterial Bleeding) [PD]",
  "items": ["Apply direct pressure", "Apply tourniquet 5-10 cm above wound if bleeding continues", "..."],
  "authors": ["Dr. Jane Doe, CNA"],
  "reviewed_by": ["Dr. John Smith, RN"],
  "updated_at": "2026-11-22T00:00:00Z"
}
```

The schema, render path (`assets/checklists` → `ChecklistStore` → UI), and review log
examples are defined in the full design doc; per-checklist `"id"` changes with review.
