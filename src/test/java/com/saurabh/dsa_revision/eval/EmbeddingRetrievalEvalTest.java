package com.saurabh.dsa_revision.eval;

import com.saurabh.dsa_revision.client.GeminiEmbeddingModel;
import com.saurabh.dsa_revision.entity.HintReference;
import com.saurabh.dsa_revision.entity.Problem;
import com.saurabh.dsa_revision.rag.EmbeddingHintRetriever;
import com.saurabh.dsa_revision.rag.EmbeddingTexts;
import com.saurabh.dsa_revision.rag.HintRetriever;
import com.saurabh.dsa_revision.rag.TagHintRetriever;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.util.List;

/**
 * Retrieval eval for the embedding retriever, using real Gemini embeddings.
 * Vectors are cached in .eval-cache/, so only the first run calls the API
 * (about 2 batched calls: one for the corpus, one for all queries).
 *
 * Calls {@code rank()} directly, NOT {@code retrieve()}: retrieve() silently falls back
 * to tag matching on API errors, which would report baseline numbers under this name.
 *
 * Optional env: GEMINI_EMBEDDING_MODEL (default gemini-embedding-2).
 */
@Tag("eval")
@EnabledIfEnvironmentVariable(named = "GEMINI_API_KEY", matches = ".+")
class EmbeddingRetrievalEvalTest {

    private static final int K = 3;

    @Test
    void embeddingRetriever() throws Exception {
        var model = new CachingEmbeddingModel(new GeminiEmbeddingModel(
                System.getenv("GEMINI_API_KEY"),
                System.getenv().getOrDefault("GEMINI_EMBEDDING_MODEL", "gemini-embedding-2")));

        // Warm the cache with all queries in one batch.
        List<EvalCase> cases = RetrievalEvalTest.cases();
        model.embedQueries(cases.stream().map(c -> EmbeddingTexts.query(c.toProblem())).toList());

        var embedding = new EmbeddingHintRetriever(model, new TagHintRetriever(), 0.8, 0.2, 0.0);
        HintRetriever noFallback = new HintRetriever() {
            @Override public String name() { return embedding.name(); }
            @Override public List<HintReference> retrieve(Problem q, List<HintReference> corpus, int k) {
                return embedding.rank(q, corpus, k).stream().map(EmbeddingHintRetriever.Scored::entry).toList();
            }
        };

        RetrievalEvalTest.evaluate(noFallback);
        writeScores(embedding, cases);
        System.out.println("Embedding API calls this run: " + model.apiCalls + " (0 = all cached)");
    }

    /** Per-case scores, for choosing hints.retrieval.min-score. */
    private static void writeScores(EmbeddingHintRetriever r, List<EvalCase> cases) throws Exception {
        StringBuilder sb = new StringBuilder("""
                # Retrieval scores: %s

                score = 0.8 × cosine + 0.2 × tag match. ✅ = expected problem.

                | Query | #1 | #2 | #3 |
                |---|---|---|---|
                """.formatted(r.name()));
        for (EvalCase c : cases) {
            sb.append("| ").append(c.title());
            for (var s : r.rank(c.toProblem(), RetrievalEvalTest.corpus(), K)) {
                sb.append(" | %s%s %.3f (cos %.3f)".formatted(
                        c.expected().contains(s.entry().getProblemName()) ? "✅ " : "",
                        s.entry().getProblemName(), s.score(), s.semantic()));
            }
            sb.append(" |\n");
        }
        EvalReport.publish("retrieval-scores-" + EvalReport.slug(r.name()) + ".md", sb.toString());
    }
}
