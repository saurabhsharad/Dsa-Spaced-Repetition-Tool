package com.saurabh.dsa_revision.rag;

import java.util.List;

/** Turns text into vectors whose cosine similarity reflects similarity in meaning. */
public interface EmbeddingModel {

    /** Identifies the model; stored with each vector so a model change triggers re-embedding. */
    String name();

    /** Embeds reference documents (the hint corpus). */
    List<float[]> embedDocuments(List<EmbeddingTexts.Doc> docs);

    /** Embeds search queries (problems the user is stuck on). */
    List<float[]> embedQueries(List<String> queries);

    default float[] embedQuery(String query) {
        return embedQueries(List.of(query)).get(0);
    }
}
