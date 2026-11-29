package com.saurabh.dsa_revision.eval;

import com.saurabh.dsa_revision.entity.HintReference;
import com.saurabh.dsa_revision.loader.HintDocLoader;
import com.saurabh.dsa_revision.rag.HintRetriever;
import com.saurabh.dsa_revision.rag.TagHintRetriever;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Measures how well a retriever finds related reference problems.
 * Runs entirely in memory against hints.txt (no database or API key).
 *
 * Metrics (k = 3):
 *   Hit@3    - share of cases with at least one expected problem in the top 3
 *   MRR@3    - mean of 1/rank of the first expected problem (0 if none in top 3)
 *   Recall@3 - share of all expected problems that were retrieved
 *   Empty    - share of cases where nothing was retrieved (prompt gets no context)
 */
@Tag("eval")
class RetrievalEvalTest {

    private static final int K = 3;

    private static List<HintReference> corpus;
    private static List<EvalCase> cases;

    @BeforeAll
    static void load() throws Exception {
        if (corpus == null) corpus = HintDocLoader.loadClasspathCorpus();
        if (cases == null) cases = EvalCase.load();
    }

    static List<HintReference> corpus() throws Exception {
        load();
        return corpus;
    }

    static List<EvalCase> cases() throws Exception {
        load();
        return cases;
    }

    @Test
    void everyExpectedProblemExistsInCorpus() {
        Set<String> names = corpus.stream().map(HintReference::getProblemName).collect(Collectors.toSet());
        for (EvalCase c : cases) {
            assertThat(names).as("expected problems for '%s'", c.title()).containsAll(c.expected());
            assertThat(names).as("query '%s' must not be in the corpus", c.title()).doesNotContain(c.title());
        }
    }

    @Test
    void tagRetrieverBaseline() throws Exception {
        evaluate(new TagHintRetriever());
    }

    static Metrics evaluate(HintRetriever retriever) throws Exception {
        load();
        double hits = 0, mrr = 0, found = 0, totalExpected = 0, empty = 0;
        StringBuilder rows = new StringBuilder();

        for (EvalCase c : cases) {
            List<String> top = retriever.retrieve(c.toProblem(), corpus, K).stream()
                    .map(HintReference::getProblemName).toList();

            int rank = 0;
            for (int i = 0; i < top.size(); i++) {
                if (c.expected().contains(top.get(i))) { rank = i + 1; break; }
            }
            long matched = top.stream().filter(c.expected()::contains).count();

            if (rank > 0) { hits++; mrr += 1.0 / rank; }
            if (top.isEmpty()) empty++;
            found += matched;
            totalExpected += c.expected().size();

            rows.append("| %s | `%s` | %s | %s |\n".formatted(
                    c.title(), c.topic(),
                    top.isEmpty() ? "_(nothing)_" : String.join(", ", top),
                    rank > 0 ? "✅ #" + rank : "❌"));
        }

        int n = cases.size();
        Metrics m = new Metrics(hits / n, mrr / n, found / totalExpected, empty / n);

        String report = """
                # Retrieval eval: %s

                %d cases, %d corpus entries, k = %d

                | Metric | Value |
                |---|---|
                | Hit@3 | %.2f |
                | MRR@3 | %.2f |
                | Recall@3 | %.2f |
                | Empty retrievals | %.0f%% |

                | Query | Topic | Retrieved (top 3) | First hit |
                |---|---|---|---|
                %s""".formatted(retriever.name(), n, corpus.size(), K,
                m.hitAt3(), m.mrr(), m.recall(), m.emptyRate() * 100, rows);

        EvalReport.publish("retrieval-" + EvalReport.slug(retriever.name()) + ".md", report);
        return m;
    }

    record Metrics(double hitAt3, double mrr, double recall, double emptyRate) {}
}
