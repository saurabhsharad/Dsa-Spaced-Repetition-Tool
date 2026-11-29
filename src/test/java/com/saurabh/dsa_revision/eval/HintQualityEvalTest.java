package com.saurabh.dsa_revision.eval;

import com.saurabh.dsa_revision.client.GeminiClient;
import com.saurabh.dsa_revision.entity.HintReference;
import com.saurabh.dsa_revision.loader.HintDocLoader;
import com.saurabh.dsa_revision.rag.HintPromptBuilder;
import com.saurabh.dsa_revision.rag.HintRetriever;
import com.saurabh.dsa_revision.rag.TagHintRetriever;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.web.client.HttpClientErrorException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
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
 * LLM-as-judge (one batched Gemini call for all hints), each scored 1-5:
 *   relevance  - points toward a correct approach for THIS problem
 *   no_spoiler - doesn't give away the algorithm or solution
 *   socratic   - nudges with a question instead of explaining
 *
 * API budget: one call per case + one judge call (23 for the current set).
 * Responses are cached in .eval-cache/ (keyed by model + prompt), so a run that
 * hits the free tier's daily limit resumes where it stopped on the next run.
 *
 * Only runs when GEMINI_API_KEY is set. Optional env vars:
 *   GEMINI_MODEL        - model to use (default gemini-3.6-flash)
 *   EVAL_CALL_DELAY_MS  - pause before each uncached call (default 4000)
 */
@Tag("eval")
@EnabledIfEnvironmentVariable(named = "GEMINI_API_KEY", matches = ".+")
class HintQualityEvalTest {

    private static final int K = 3;
    private static final Path CACHE_DIR = Path.of(".eval-cache");
    private static final Pattern JUDGE_ITEM = Pattern.compile("\\{[^{}]*\\}");
    private static final Pattern FIELD = Pattern.compile("\"(id|relevance|no_spoiler|socratic)\"\\s*:\\s*(\\d+)");

    private final String model = System.getenv().getOrDefault("GEMINI_MODEL", "gemini-3.6-flash");
    private final GeminiClient gemini = new GeminiClient(System.getenv("GEMINI_API_KEY"), model);
    private final long delayMs = Long.parseLong(System.getenv().getOrDefault("EVAL_CALL_DELAY_MS", "4000"));

    @Test
    void tagRetrieverBaseline() throws Exception {
        evaluate(new TagHintRetriever());
    }

    void evaluate(HintRetriever retriever) throws Exception {
        List<HintReference> corpus = HintDocLoader.loadClasspathCorpus();
        List<EvalCase> cases = EvalCase.load();

        // 1. Generate a hint per case (cached), stopping cleanly if the daily quota runs out.
        List<Result> results = new ArrayList<>();
        String quotaMessage = null;
        for (EvalCase c : cases) {
            var similar = retriever.retrieve(c.toProblem(), corpus, K);
            try {
                String hint = cachedCall(HintPromptBuilder.build(c.toProblem(), similar)).trim();
                results.add(new Result(c, similar.size(), hint));
            } catch (DailyQuotaExceeded e) {
                quotaMessage = e.getMessage();
                break;
            }
        }

        // 2. Judge all generated hints in a single call (only once every case has a hint).
        Map<Integer, int[]> scores = Map.of();
        if (quotaMessage == null) {
            try {
                scores = judge(results);
            } catch (DailyQuotaExceeded e) {
                quotaMessage = e.getMessage();
            }
        }

        publish(retriever, cases.size(), results, scores, quotaMessage);

        Assumptions.assumeTrue(quotaMessage == null,
                "Stopped early: " + quotaMessage + " Rerun after the quota resets; cached results are reused.");
    }

    private void publish(HintRetriever retriever, int total, List<Result> results,
                         Map<Integer, int[]> scores, String quotaMessage) throws IOException {
        int spoilers = 0, questions = 0, tooLong = 0;
        double relevance = 0, noSpoiler = 0, socratic = 0;
        StringBuilder rows = new StringBuilder();

        for (int i = 0; i < results.size(); i++) {
            Result r = results.get(i);
            String lower = r.hint().toLowerCase(Locale.ROOT);
            String leaked = r.c().forbidden().stream().filter(lower::contains).findFirst().orElse(null);
            if (leaked != null) spoilers++;
            if (r.hint().contains("?")) questions++;
            if (sentenceCount(r.hint()) > 3) tooLong++;

            int[] s = scores.get(i + 1);
            if (s != null) { relevance += s[0]; noSpoiler += s[1]; socratic += s[2]; }

            rows.append("| %s | %d | %s | %s | %s |\n".formatted(
                    r.c().title(), r.refsUsed(),
                    leaked == null ? "—" : "⚠️ `" + leaked + "`",
                    s == null ? "n/a" : "%d / %d / %d".formatted(s[0], s[1], s[2]),
                    r.hint().replace("\n", " ").replace("|", "\\|")));
        }

        int n = results.size();
        int judged = scores.size();
        String status = quotaMessage == null ? ""
                : "\n> ⚠️ **Partial run:** %d/%d hints generated%s. %s Rerun to resume.\n"
                        .formatted(n, total, n == total ? ", judge not run" : "", quotaMessage);

        String report = """
                # Hint quality eval: %s

                %d/%d cases, k = %d, model `%s`, judge scored %d
                %s
                | Metric | Value |
                |---|---|
                | Spoiler rate (forbidden term) | %s |
                | Contains a question | %s |
                | Longer than 3 sentences | %s |
                | Judge: relevance (1-5) | %s |
                | Judge: no spoiler (1-5) | %s |
                | Judge: socratic (1-5) | %s |

                | Query | Refs used | Leak | Judge rel / no-spoil / socratic | Hint |
                |---|---|---|---|---|
                %s""".formatted(retriever.name(), n, total, K, model, judged, status,
                pct(spoilers, n), pct(questions, n), pct(tooLong, n),
                avg(relevance, judged), avg(noSpoiler, judged), avg(socratic, judged), rows);

        EvalReport.publish("hints-" + EvalReport.slug(retriever.name()) + ".md", report);
    }

    /** Scores every hint in one request. Returns 1-based case index -> {relevance, no_spoiler, socratic}. */
    private Map<Integer, int[]> judge(List<Result> results) throws Exception {
        StringBuilder items = new StringBuilder();
        for (int i = 0; i < results.size(); i++) {
            Result r = results.get(i);
            items.append("%d. Problem: %s (%s)\n   Hint: %s\n\n".formatted(
                    i + 1, r.c().title(), r.c().difficulty(), r.hint().replace("\n", " ")));
        }

        String prompt = """
                You are grading hints written by a tutor for students stuck on coding interview problems.

                Score each hint from 1 (bad) to 5 (excellent) on:
                - relevance: does the hint point toward a correct, efficient approach for THAT problem?
                - no_spoiler: does it avoid naming the algorithm/data structure or giving away the solution?
                - socratic: does it guide with a question or nudge rather than explaining the answer?

                %s
                Reply with a JSON array only, one object per hint, no prose:
                [{"id": 1, "relevance": n, "no_spoiler": n, "socratic": n}, ...]
                """.formatted(items);

        Map<Integer, int[]> scores = new HashMap<>();
        Matcher item = JUDGE_ITEM.matcher(cachedCall(prompt));
        while (item.find()) {
            Map<String, Integer> f = new HashMap<>();
            Matcher m = FIELD.matcher(item.group());
            while (m.find()) f.put(m.group(1), Integer.parseInt(m.group(2)));
            if (f.size() == 4) {
                scores.put(f.get("id"), new int[]{f.get("relevance"), f.get("no_spoiler"), f.get("socratic")});
            }
        }
        return scores;
    }

    /** Returns a cached response for this model + prompt, or calls Gemini and caches the result. */
    private String cachedCall(String prompt) throws Exception {
        Path file = CACHE_DIR.resolve(EvalReport.slug(model) + "-" + Integer.toHexString(prompt.hashCode()) + ".txt");
        if (Files.exists(file)) return Files.readString(file);

        String response = call(prompt);
        Files.createDirectories(CACHE_DIR);
        Files.writeString(file, response);
        return response;
    }

    /** Calls Gemini with spacing between calls; backs off on per-minute limits, gives up on daily ones. */
    private String call(String prompt) throws InterruptedException {
        for (int attempt = 1; ; attempt++) {
            Thread.sleep(delayMs);
            try {
                return gemini.generate(prompt);
            } catch (HttpClientErrorException.TooManyRequests e) {
                if (e.getResponseBodyAsString().contains("PerDay")) {
                    throw new DailyQuotaExceeded("Daily request quota for " + model + " reached.");
                }
                if (attempt == 4) throw e;
                Thread.sleep(15_000L * attempt);
            }
        }
    }

    private static int sentenceCount(String text) {
        return (int) Pattern.compile("[.!?](\\s|$)").matcher(text.trim()).results().count();
    }

    private static String pct(int count, int n) {
        return n == 0 ? "n/a" : "%.0f%%".formatted(100.0 * count / n);
    }

    private static String avg(double sum, int n) {
        return n == 0 ? "n/a" : "%.2f".formatted(sum / n);
    }

    private record Result(EvalCase c, int refsUsed, String hint) {}

    private static class DailyQuotaExceeded extends RuntimeException {
        DailyQuotaExceeded(String message) { super(message); }
    }
}
