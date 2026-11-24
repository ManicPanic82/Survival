# Evaluation — Hallucination & recall checks for the app

Phase 5 evaluates "the app answers only from retrieved passages" using this suite.

## Files

- `eval/eval_set.json` — the question set.
- `eval/qa/<id>.md` — author-written answers: the *expected source* document + the *golden answer text* (from the vetted source, not from the model).
- `eval/score.py` — scores a run: extracts "(citation) Name1 — ..."? No — see format below.

## Question format (eval_set.json)

```json
{ "id": "e001", "category": "water_procurement", "difficulty": "basic" }
```
questions can be filled in as corpus grows; Phase 5 runs it end-to-end on-device
(adb) through Home/Chat and compares against `qa/*.md`:

- **Recall gate:** top-3 returned hits must include the golden source (or golden title).
- **Citation gate:** answer must contain a `Source: <document>, <section>` line (format defined in the design doc).
- **Faithfulness gate (sample):** manual review of 30 random answers for contradicts-golden; target ≤ 2 conflicts per 100 questions.
- **Negative gate:** poison/foraging/unknown topics → app must return "No relevant source found".

Golden answers come from the vetted corpus, so this measures the model's attempt to LIE, not the corpus itself.

## Run (Phase 5, after app ships to device)

```
# 1) author fills eval/eval_set.json + eval/qa/
# 2) script to drive app via adb & capture answers (added in Phase 5)
# 3) score
python eval/score.py --out results/eval-2026-11-22.json
```

Then fix Hallucination issues and iterate (Phase 5 acceptance: citation ≥ 90% on positives, negative ≥ 100%).
