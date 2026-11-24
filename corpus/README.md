# Corpus (vetted survival & first-aid texts)

The app ships only vetted texts in this directory. Anything bundled = legal risk = legal review, so the sources below must pass the license audit recorded in `LICENSE.txt` before they are added.

## Sourcing rules (all hard rules for the app)

1. **No survival advice is invented by this repo.** Text must come from a source; see `corpus/LICENSE.txt`. The app design itself is *not* the expert — the *search* finds it (docs/PHASE1.md + full design docs by head_programmer).
2. Only well-known public-domain or openly licensed sources; user-verified attribution on each file.
3. Every file: one `.md` file, one source topic, ~400-char chunks; automated layout handled by `scripts/prepare_corpus.py`.
4. After adding texts: run `python scripts/prepare_corpus.py` (creates `app/src/main/assets/corpus.db`) and `python scripts/verify_db.py`.

## Recommended sources (verify licenses yourself — no web search in this environment)

- **FM 21-76 — The U.S. Army Survival Manual** (US DoD field manual; public domain in principle — verify) — sections: *Water Procurement*, *Plants (regional availability)*, *Shelter*, *Evasion*, *Smallboat sea survival*.
- **U.S. military field manuals / lesson-learned texts** (FM 21-91, FM 21-165, TM 22-500): wound care, immersion protection, rations alternatives, expulsion.
- **Offline knowledge dumps**: Kiwix/ZIM dumps of Wikipedia / WikiMed /ovichron — *check every license*; Kiwix is CC-BY-NC — needs the user-facing attribution; pick dumps whose terms allow offline use.
- **Wide-read user handbooks (e.g., various manual PDFs)** — only if cleared by a licentory.

## License audit trail (must be complete for Phase 6)

`corpus/LICENSE.txt` — for each corpus file:
```
<file>: <source name>, <edition>, <author/publisher>, <URL>, <license>, <copyright status>
```
See `checklists/` for the separate UI checklist files (human-reviewed; see `checklists/README.md`).
