package com.saurabh.dsa_revision.rag;

import com.saurabh.dsa_revision.entity.HintReference;
import com.saurabh.dsa_revision.entity.Problem;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Semantic retriever: ranks corpus entries by
 *
 *   score = semanticWeight * cosine(query, entry) + tagWeight * tagMatch(topic, entry tags)
 *
 * The query is the problem's title, topic and notes, so a topic typed as "Sliding Window",
 * "DP" or left vague still finds related problems. The problem's own corpus entry is excluded
 * (otherwise its stored hint would just be paraphrased back), and entries below
 * {@code minScore} are dropped so weak matches don't pollute the prompt.
 *
 * If the embedding API is unavailable it falls back to the tag retriever.
 */
@Primary
@Component
@ConditionalOnProperty(name = "hints.retriever", havingValue = "embedding", matchIfMissing = true)
public class EmbeddingHintRetriever implements HintRetriever {

    private static final Logger log = LoggerFactory.getLogger(EmbeddingHintRetriever.class);
    private static final int QUERY_CACHE_LIMIT = 1_000;

    /** Common shorthands that never appear literally in corpus tags. */
    private static final Map<String, String> TAG_ALIASES = Map.of(
            "dp", "dynamic-programming",
            "hash-map", "hashmap",
            "hash-table", "hashmap",
            "hashing", "hashmap");

    private final EmbeddingModel model;
    private final HintRetriever fallback;
    private final double semanticWeight;
    private final double tagWeight;
    private final double minScore;
    private final Map<String, float[]> queryCache = new ConcurrentHashMap<>();

    public EmbeddingHintRetriever(EmbeddingModel model,
                                  TagHintRetriever fallback,
                                  @Value("${hints.retrieval.semantic-weight:0.8}") double semanticWeight,
                                  @Value("${hints.retrieval.tag-weight:0.2}") double tagWeight,
                                  @Value("${hints.retrieval.min-score:0.0}") double minScore) {
        this.model = model;
        this.fallback = fallback;
        this.semanticWeight = semanticWeight;
        this.tagWeight = tagWeight;
        this.minScore = minScore;
    }

    @Override
    public String name() {
        return "embedding+tags (" + model.name() + ")";
    }

    @Override
    public List<HintReference> retrieve(Problem query, List<HintReference> corpus, int k) {
        try {
            return rank(query, corpus, k).stream().map(Scored::entry).toList();
        } catch (RuntimeException e) {
            log.warn("Embedding retrieval failed ({}); falling back to {}.", e.getMessage(), fallback.name());
            return fallback.retrieve(query, corpus, k);
        }
    }

    /** Top-k entries with their scores, highest first. */
    public List<Scored> rank(Problem query, List<HintReference> corpus, int k) {
        CorpusEmbedder.embedMissing(corpus, model);
        float[] q = queryCache.computeIfAbsent(EmbeddingTexts.query(query), this::embedQuery);
        Set<String> topicTags = topicTags(query.getTopic());
        String title = query.getTitle() == null ? "" : query.getTitle().trim();

        return corpus.stream()
                .filter(h -> !h.getProblemName().equalsIgnoreCase(title))
                .map(h -> {
                    double semantic = Vectors.cosine(q, Vectors.fromBytes(h.getEmbedding()));
                    double tag = tagsOf(h).stream().anyMatch(topicTags::contains) ? 1 : 0;
                    return new Scored(h, semanticWeight * semantic + tagWeight * tag, semantic, tag > 0);
                })
                .filter(s -> s.score() >= minScore)
                .sorted(Comparator.comparingDouble(Scored::score).reversed())
                .limit(k)
                .toList();
    }

    private float[] embedQuery(String text) {
        if (queryCache.size() >= QUERY_CACHE_LIMIT) queryCache.clear();
        return model.embedQuery(text);
    }

    /**
     * Tag spellings a typed topic could mean: "Two Pointers" -> {two-pointers, two-pointer},
     * "Trees" -> {trees, tree}, "DP" -> {dynamic-programming}.
     */
    static Set<String> topicTags(String topic) {
        if (topic == null || topic.isBlank()) return Set.of();
        String t = normalize(topic);
        t = TAG_ALIASES.getOrDefault(t, t);
        if (t.length() > 3 && t.endsWith("s") && !t.endsWith("ss")) return Set.of(t, t.substring(0, t.length() - 1));
        return Set.of(t);
    }

    private static Set<String> tagsOf(HintReference h) {
        return Arrays.stream(h.getTags().split(",")).map(EmbeddingHintRetriever::normalize).collect(Collectors.toSet());
    }

    private static String normalize(String s) {
        return s.trim().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("(^-|-$)", "");
    }

    public record Scored(HintReference entry, double score, double semantic, boolean tagMatch) {}
}
