# AI Specification

**Initial model candidate:** Qwen3.5-2B  
**Working model names:** Qwen-Survival and Qwen-Survival-finetuned  
**Status:** Candidate only; model, licence, runtime, and device fit require validation.

## 1. Purpose

Provide local natural-language understanding and clear explanations grounded in the installed, reviewed knowledge library. The model is not the source of truth for life-critical instructions.

## 2. Required capabilities

- Understand everyday questions and emergency descriptions.
- Ask concise clarifying questions when essential context is missing.
- Identify likely urgent/high-risk intent and defer to deterministic safety handling.
- Retrieve and explain relevant local records.
- Respect language and jurisdiction metadata.
- State when relevant evidence is missing, stale, or out of scope.
- Avoid fabricating sources, emergency numbers, procedures, or certainty.
- Provide concise, actionable explanations with clear escalation when appropriate.

## 3. Model strategy

Qwen3.5-2B is the starting candidate from the product discussion, not a fixed dependency. Confirm the exact model release, model card, supported format, licence, and redistribution permissions before use.

Evaluate:
- Original model baseline.
- Quantised variants at multiple sizes/precision levels.
- Supervised fine-tuned candidate.
- Further refined candidate only if evaluation demonstrates measurable benefit.

Keep a record of model identifier, exact revision/hash, tokenizer, licence, training data lineage, quantisation, and evaluation results.

## 4. Inference requirements

- Fully local inference for the offline AI feature.
- Runtime adapter separated from UI and domain code.
- Model packages downloaded separately from the APK.
- Verify model package integrity before loading.
- Preflight memory/storage and expose supported model profiles.
- Support cancellation, lifecycle-safe unloading, and recovery after load/generation failure.
- Do not silently switch to cloud inference.
- If local inference is unsupported, retain emergency and knowledge functionality.

## 5. Retrieval-grounded generation

The assistant should receive only relevant, eligible knowledge records, including stable record IDs and source metadata. The answer must distinguish source-backed information from general explanation. The UI should expose the supporting records.

If retrieval finds no suitable evidence, the model must not fill the gap with invented life-critical specifics. It should say that the local library does not contain a verified answer and direct the user to appropriate official/professional help.

## 6. Training data

Training examples must be traceable to source material or clearly labelled synthetic conversational transformations of approved content. Keep training, validation, and test sets separated by scenario/source to reduce leakage.

Each example should include where applicable:
- Stable ID and category
- User scenario/question
- Context needed to answer
- Expected response or response outline
- Risk level and escalation requirement
- Jurisdiction and language
- Supporting source IDs
- Reviewer and review status
- Dataset version and licence/provenance

The previously discussed initial target of approximately 300 reviewed scenarios is a planning target, not a quality guarantee. Expand based on coverage analysis and expert review rather than optimising for record count.

## 7. Evaluation

Measure:
- Groundedness and citation correctness
- Critical omission and unsafe instruction rate
- Emergency escalation recall
- Hallucinated emergency data rate
- Abstention quality when evidence is absent
- Retrieval precision/recall
- Language clarity and reading level
- Latency, memory, storage, thermal behaviour, and battery impact by device tier

Any critical unsafe failure blocks release regardless of average score.

## 8. Model governance

No model may be promoted solely because it sounds more fluent. Promotion requires reproducible evaluation, documented data provenance, licence review, and safety sign-off. Preserve a known-good model package and rollback path.
