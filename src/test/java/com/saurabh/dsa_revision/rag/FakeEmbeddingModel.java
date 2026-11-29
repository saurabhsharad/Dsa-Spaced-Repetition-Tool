package com.saurabh.dsa_revision.rag;

import java.util.List;
import java.util.Locale;

/** Deterministic bag-of-words "embedding" for tests: shared words => higher cosine. */
class FakeEmbeddingModel implements EmbeddingModel {

    private static final int DIMS = 256;

    int documentCalls;
    int queryCalls;
    boolean failing;

    @Override
    public String name() {
        return "fake";
    }

    @Override
    public List<float[]> embedDocuments(List<EmbeddingTexts.Doc> docs) {
        check();
        documentCalls++;
        return docs.stream().map(d -> vector(d.title() + " " + d.text())).toList();
    }

    @Override
    public List<float[]> embedQueries(List<String> queries) {
        check();
        queryCalls++;
        return queries.stream().map(FakeEmbeddingModel::vector).toList();
    }

    private void check() {
        if (failing) throw new IllegalStateException("embedding API down");
    }

    static float[] vector(String text) {
        float[] v = new float[DIMS];
        for (String w : text.toLowerCase(Locale.ROOT).split("[^a-z0-9]+")) {
            if (w.length() > 2) v[Math.floorMod(w.hashCode(), DIMS)] += 1;
        }
        return v;
    }
}
