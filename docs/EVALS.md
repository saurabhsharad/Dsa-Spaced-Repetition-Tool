# RAG evaluation

Measures the hint feature in two parts: does **retrieval** find related reference problems, and are the **generated hints** any good.

## How to run

```bash
# Retrieval only: in memory, no database or API key needed
./mvnw test -Dtest=RetrievalEvalTest

# Retrieval + hint quality: ~23 Gemini calls (one per case + one judge call), cached in .eval-cache/
GEMINI_API_KEY=your_key ./mvnw test -Dtest='RetrievalEvalTest,HintQualityEvalTest'
```

Reports are written to `target/eval/*.md`.

**Free-tier quota:** Gemini's free tier allows only about 20 requests per day per model. If the limit is hit, the test writes a partial report and is marked skipped; rerun after the reset and it resumes from the cache. Set `GEMINI_MODEL` to use a model with a higher free quota.

## Test set

[`src/test/resources/eval/cases.txt`](../src/test/resources/eval/cases.txt): 22 problems that are **not** in `hints.txt`. Each lists the topic a user would plausibly type, the corpus problems that share its technique, and terms that would count as a spoiler. About half the topics match the corpus tag spelling (`sliding-window`), and half use natural phrasing (`Sliding Window`, `DP`, `Trees`).

## Metrics

| Metric | Meaning |
|---|---|
| Hit@3 | Share of cases with at least one expected problem in the top 3 |
| MRR@3 | Average of 1/rank of the first correct result: rewards ranking it first |
| Recall@3 | Share of all expected problems that were retrieved |
| Empty retrievals | Cases where nothing was found, so Gemini gets no examples |
| Spoiler rate | Hint contains a forbidden term (e.g. "sliding window") |
| Judge scores | Gemini grades each hint 1–5 for relevance, avoiding spoilers, and Socratic style |

The judge uses the same model that writes the hints, so its scores are best for comparing versions, not as absolute quality.

## Results

### Retrieval

| Retriever | Hit@3 | MRR@3 | Recall@3 | Empty |
|---|---|---|---|---|
| Tag `LIKE %topic%` (baseline, 2026-11-29) | 0.55 | 0.44 | 0.42 | 45% |

**What the baseline shows:**
- **Every multi-word, plural or abbreviated topic retrieves nothing:** `Two Pointers`, `Sliding Window`, `Dynamic Programming`, `DP`, `Binary Search`, `Graphs`, `Trees`, `Arrays`, `Intervals`, `Heap / Priority Queue`. In 10 of 22 cases the prompt has no examples at all.
- **Some hits are luck.** Broad topics like `array` or `string` return the first matching rows in file order, so "Product of Array Except Self" gets Two Sum and Valid Parentheses, which are unrelated.
- **The title is never used**, even though it's the strongest signal.

### Hint quality

Not run yet (needs `GEMINI_API_KEY`).
