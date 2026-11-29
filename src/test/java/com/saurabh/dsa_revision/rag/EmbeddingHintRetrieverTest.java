package com.saurabh.dsa_revision.rag;

import com.saurabh.dsa_revision.entity.Difficulty;
import com.saurabh.dsa_revision.entity.HintReference;
import com.saurabh.dsa_revision.entity.Problem;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class EmbeddingHintRetrieverTest {

    private FakeEmbeddingModel model;
    private List<HintReference> corpus;

    @BeforeEach
    void setUp() {
        model = new FakeEmbeddingModel();
        corpus = List.of(
                entry("Longest Substring Without Repeating Characters", "string, hashmap, sliding-window",
                        "Grow a window over the substring and shrink it when a character repeats."),
                entry("Maximum Depth of Binary Tree", "tree, dfs, recursion",
                        "How deep is the tree below each node?"),
                entry("Trapping Rain Water", "array, two-pointers",
                        "Water above a bar depends on the tallest bars to its left and right."),
                entry("Coin Change", "array, dynamic-programming",
                        "Fewest coins for each smaller amount builds up to the target amount."));
    }

    private EmbeddingHintRetriever retriever(double minScore) {
        return new EmbeddingHintRetriever(model, new TagHintRetriever(), 0.8, 0.2, minScore);
    }

    @Test
    void ranksSemanticallyRelatedProblemFirst() {
        var top = retriever(0).retrieve(problem("Minimum Window Substring", "Sliding Window"), corpus, 3);

        assertThat(top).first().extracting(HintReference::getProblemName)
                .isEqualTo("Longest Substring Without Repeating Characters");
    }

    @Test
    void excludesTheProblemsOwnEntry() {
        var top = retriever(0).retrieve(problem("Coin Change", "dynamic-programming"), corpus, 3);

        assertThat(top).extracting(HintReference::getProblemName).doesNotContain("Coin Change");
    }

    @Test
    void naturalTopicPhrasingStillGetsTagBoost() {
        var scored = retriever(0).rank(problem("Container With Most Water", "Two Pointers"), corpus, 4);

        assertThat(scored).filteredOn(EmbeddingHintRetriever.Scored::tagMatch)
                .extracting(s -> s.entry().getProblemName())
                .containsExactly("Trapping Rain Water");
    }

    @Test
    void normalisesTopicsToTagSpellings() {
        assertThat(EmbeddingHintRetriever.topicTags("Two Pointers")).contains("two-pointers");
        assertThat(EmbeddingHintRetriever.topicTags("two-pointers")).contains("two-pointers");
        assertThat(EmbeddingHintRetriever.topicTags("Trees")).contains("tree");
        assertThat(EmbeddingHintRetriever.topicTags("DP")).contains("dynamic-programming");
        assertThat(EmbeddingHintRetriever.topicTags("  ")).isEmpty();
    }

    @Test
    void dropsMatchesBelowMinScore() {
        var top = retriever(0.99).retrieve(problem("Number of Islands", "graph"), corpus, 3);

        assertThat(top).isEmpty();
    }

    @Test
    void embedsCorpusOnceAndCachesQueries() {
        var r = retriever(0);
        Problem p = problem("Minimum Window Substring", "Sliding Window");

        r.retrieve(p, corpus, 3);
        r.retrieve(p, corpus, 3);

        assertThat(model.documentCalls).isEqualTo(1);
        assertThat(model.queryCalls).isEqualTo(1);
        assertThat(corpus).allSatisfy(h -> assertThat(h.getEmbeddingModel()).isEqualTo("fake"));
    }

    @Test
    void fallsBackToTagMatchingWhenEmbeddingFails() {
        model.failing = true;
        Problem p = problem("Container With Most Water", "two-pointers");

        var top = retriever(0).retrieve(p, corpus, 3);

        assertThat(top).isEqualTo(new TagHintRetriever().retrieve(p, corpus, 3));
        assertThat(top).extracting(HintReference::getProblemName).containsExactly("Trapping Rain Water");
    }

    private static HintReference entry(String name, String tags, String hint) {
        HintReference h = new HintReference();
        h.setProblemName(name);
        h.setDifficulty("Medium");
        h.setTags(tags);
        h.setHintText(hint);
        h.setSolutionText("-");
        return h;
    }

    private static Problem problem(String title, String topic) {
        Problem p = new Problem();
        p.setTitle(title);
        p.setTopic(topic);
        p.setDifficulty(Difficulty.MEDIUM);
        return p;
    }
}
