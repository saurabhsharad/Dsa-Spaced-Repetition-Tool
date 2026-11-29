# RAG evaluation

Measures the hint feature in two parts: does **retrieval** find related reference problems, and are the **generated hints** any good.

## How to run

```bash
# Retrieval, tag baseline only: in memory, no database or API key needed
./mvnw test -Dtest=RetrievalEvalTest

# Retrieval, tag baseline + embedding retriever: ~2 batched embedding calls, then cached in .eval-cache/
GEMINI_API_KEY=your_key ./mvnw test -Dtest='RetrievalEvalTest,EmbeddingRetrievalEvalTest'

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
| Embeddings (`gemini-embedding-2`) + tag boost (2026-11-29) | **1.00** | **0.95** | **0.89** | **0%** |

**What the baseline shows:**
- **Every multi-word, plural or abbreviated topic retrieves nothing:** `Two Pointers`, `Sliding Window`, `Dynamic Programming`, `DP`, `Binary Search`, `Graphs`, `Trees`, `Arrays`, `Intervals`, `Heap / Priority Queue`. In 10 of 22 cases the prompt has no examples at all.
- **Some hits are luck.** Broad topics like `array` or `string` return the first matching rows in file order, so "Product of Array Except Self" gets Two Sum and Valid Parentheses, which are unrelated.
- **The title is never used**, even though it's the strongest signal.

**What embeddings changed:**
- **Every case now finds a related problem**, and 20 of 22 rank one first. All 10 natural-phrasing topics that previously retrieved nothing (`Two Pointers`, `DP`, `Trees`, …) now work, because the title carries most of the meaning.
- **Remaining weak spots:** "Group Anagrams" ranks Permutation in String and Clone Graph above Top K Frequent Elements, and "Subarray Sum Equals K" puts Top K Frequent Elements first. Both are plausible but not the closest technique.
- **`min-score` stays at 0.** Cosine scores sit in a narrow band (about 0.63–0.78), and some wrong matches score higher than right ones (Group Anagrams: wrong 0.697 vs right 0.665), so no threshold cleanly separates them yet.

**Caveats:**
- The corpus has only 20 entries, so picking 3 at random would already get a hit in roughly 30% of cases. The jump from 0.55 to 1.00 is real, but the absolute number is flattered by the small corpus.
- The test set was written by the project author, and the tag aliases include `DP`, which also appears in a test case. A larger corpus and an independently written test set are the next steps to make these numbers more convincing.

### Hint quality

Not run yet (needs `GEMINI_API_KEY`).
