package com.saurabh.dsa_revision.rag;

import com.saurabh.dsa_revision.entity.HintReference;

import java.util.List;

/** Fills in embeddings for corpus entries that have none, or one from a different model. */
public final class CorpusEmbedder {

    private CorpusEmbedder() {}

    /** Embeds stale entries in place (batched) and returns the entries that were updated. */
    public static List<HintReference> embedMissing(List<HintReference> corpus, EmbeddingModel model) {
        List<HintReference> stale = corpus.stream()
                .filter(h -> h.getEmbedding() == null || !model.name().equals(h.getEmbeddingModel()))
                .toList();
        if (stale.isEmpty()) return stale;

        List<float[]> vectors = model.embedDocuments(stale.stream().map(EmbeddingTexts::document).toList());
        for (int i = 0; i < stale.size(); i++) {
            stale.get(i).setEmbedding(Vectors.toBytes(vectors.get(i)));
            stale.get(i).setEmbeddingModel(model.name());
        }
        return stale;
    }
}
