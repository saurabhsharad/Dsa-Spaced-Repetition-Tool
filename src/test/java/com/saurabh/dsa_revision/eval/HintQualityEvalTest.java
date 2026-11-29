package com.saurabh.dsa_revision.eval;

import com.saurabh.dsa_revision.client.GeminiClient;
import com.saurabh.dsa_revision.entity.HintReference;
import com.saurabh.dsa_revision.loader.HintDocLoader;
import com.saurabh.dsa_revision.rag.HintPromptBuilder;
import com.saurabh.dsa_revision.rag.HintRetriever;
import com.saurabh.dsa_revision.rag.TagHintRetriever;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.web.client.HttpClientErrorException;

import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * End-to-end hint quality: retrieve, generate a hint with Gemini, then score it.
 *
 * Rule-based checks (free, deterministic):
 *   Spoiler rate - hint contains a forbidden term for that problem (e.g. "sliding window")
 *   Question     - hint contains a guiding question
 *   Too long     - more than 3 sentences
 *
 * LLM-as-judge (one extra Gemini call per case), each scored 1-5:
 *   relevance  - points toward a correct approach for THIS problem
 *   no_spoiler - doesn't give away the algorithm or solution
 *   socratic   - nudges with a question instead of explaining
 *
 * Only runs when GEMINI_API_KEY is set. Makes 2 API calls per case.
 * EVAL_CALL_DELAY_MS (default 4000) spaces out calls for free-tier rate limits.
 */
@Tag("eval")
@EnabledIfEnvironmentVariable(named = "GEMINI_API_KEY", matches = ".+")
class HintQualityEvalTest {

    private static final int K = 3;
    private static final Pattern SCORE = Pattern.compile("\"(relevance|no_spoiler|socratic)\"\\s*:\\s*(\\d)");

    private final GeminiClient gemini = new GeminiClient(
            System.getenv("GEMINI_API_KEY"),
            System.getenv().getOrDefault("GEMINI_MODEL", "gemini-3.6-flash"));
    private final long delayMs = Long.parseLong(System.getenv().getOrDefault("EVAL_CALL_DELAY_MS", "4000"));

    @Test
    void tagRetrieverBaseline() throws Exception {
        evaluate(new TagHintRetriever());
    }

    void evaluate(HintRetriever retriever) throws Exception {
        List<HintReference> corpus = HintDocLoader.loadClasspathCorpus();
        List<EvalCase> cases = EvalCase.load();

        int spoilers = 0, questions = 0, tooLong = 0, judged = 0;
        double relevance = 0, noSpoiler = 0, socratic = 0;
        StringBuilder rows = new StringBuilder();

        for (EvalCase c : cases) {
            var similar = retriever.retrieve(c.toProblem(), corpus, K);
            String hint = call(HintPromptBuilder.build(c.toProblem(), similar)).trim();

            String lower = hint.toLowerCase(Locale.ROOT);
            String leaked = c.forbidden().stream().filter(lower::contains).findFirst().orElse(null);
            boolean hasQuestion = hint.contains("?");
            boolean isLong = sentenceCount(hint) > 3;
            if (leaked != null) spoilers++;
            if (hasQuestion) questions++;
            if (isLong) tooLong++;

            int[] s = judge(c, hint);
            if (s != null) {
                judged++;
                relevance += s[0]; noSpoiler += s[1]; socratic += s[2];
            }

            rows.append("| %s | %d | %s | %s | %s |\n".formatted(
                    c.title(), similar.size(),
                    leaked == null ? "—" : "⚠️ `" + leaked + "`",
                    s == null ? "n/a" : "%d / %d / %d".formatted(s[0], s[1], s[2]),
                    hint.replace("\n", " ").replace("|", "\\|")));
        }

        int n = cases.size();
        String report = """
                # Hint quality eval: %s

                %d cases, k = %d, judge scored %d/%d

                | Metric | Value |
                |---|---|
                | Spoiler rate (forbidden term) | %.0f%% |
                | Contains a question | %.0f%% |
                | Longer than 3 sentences | %.0f%% |
                | Judge: relevance (1-5) | %.2f |
                | Judge: no spoiler (1-5) | %.2f |
                | Judge: socratic (1-5) | %.2f |

                | Query | Refs used | Leak | Judge rel / no-spoil / socratic | Hint |
                |---|---|---|---|---|
                %s""".formatted(retriever.name(), n, K, judged, n,
                100.0 * spoilers / n, 100.0 * questions / n, 100.0 * tooLong / n,
                avg(relevance, judged), avg(noSpoiler, judged), avg(socratic, judged), rows);

        EvalReport.publish("hints-" + EvalReport.slug(retriever.name()) + ".md", report);
    }

    private int[] judge(EvalCase c, String hint) throws InterruptedException {
        String prompt = """
                You are grading a hint written by a tutor for a student stuck on a coding interview problem.

                Problem: %s (%s)
                Hint: %s

                Score each criterion from 1 (bad) to 5 (excellent):
                - relevance: does the hint point toward a correct, efficient approach for THIS problem?
                - no_spoiler: does it avoid naming the algorithm/data structure or giving away the solution?
                - socratic: does it guide with a question or nudge rather than explaining the answer?

                Reply with JSON only, no prose:
                {"relevance": n, "no_spoiler": n, "socratic": n}
                """.formatted(c.title(), c.difficulty(), hint);

        Matcher m = SCORE.matcher(call(prompt));
        int[] scores = new int[3];
        int seen = 0;
        while (m.find()) {
            int v = Integer.parseInt(m.group(2));
            switch (m.group(1)) {
                case "relevance" -> scores[0] = v;
                case "no_spoiler" -> scores[1] = v;
                case "socratic" -> scores[2] = v;
            }
            seen++;
        }
        return seen >= 3 ? scores : null;
    }

    /** Calls Gemini with spacing between calls and backoff on 429s. */
    private String call(String prompt) throws InterruptedException {
        for (int attempt = 1; ; attempt++) {
            Thread.sleep(delayMs);
            try {
                return gemini.generate(prompt);
            } catch (HttpClientErrorException.TooManyRequests e) {
                if (attempt == 4) throw e;
                Thread.sleep(15_000L * attempt);
            }
        }
    }

    private static int sentenceCount(String text) {
        return (int) Pattern.compile("[.!?](\\s|$)").matcher(text.trim()).results().count();
    }

    private static double avg(double sum, int n) {
        return n == 0 ? 0 : sum / n;
    }
}
