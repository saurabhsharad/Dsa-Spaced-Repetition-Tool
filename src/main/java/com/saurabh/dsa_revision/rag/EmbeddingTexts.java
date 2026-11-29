package com.saurabh.dsa_revision.rag;

import com.saurabh.dsa_revision.entity.HintReference;
import com.saurabh.dsa_revision.entity.Problem;

/** Builds the text that gets embedded for corpus entries and for queries. */
public final class EmbeddingTexts {

    private EmbeddingTexts() {}

    public record Doc(String title, String text) {}

    public static Doc document(HintReference h) {
        return new Doc(h.getProblemName(),
                "Difficulty: %s. Tags: %s. Approach: %s".formatted(
                        h.getDifficulty(), h.getTags(), h.getHintText()));
    }

    public static String query(Problem p) {
        StringBuilder sb = new StringBuilder(p.getTitle());
        if (p.getTopic() != null && !p.getTopic().isBlank()) sb.append(". Topic: ").append(p.getTopic());
        if (p.getNotes() != null && !p.getNotes().isBlank()) sb.append(". Notes: ").append(p.getNotes());
        return sb.toString();
    }
}
