package com.saurabh.dsa_revision.eval;

import com.saurabh.dsa_revision.rag.EmbeddingModel;
import com.saurabh.dsa_revision.rag.EmbeddingTexts;
import com.saurabh.dsa_revision.rag.Vectors;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.function.Function;

/** Caches embeddings on disk (.eval-cache/) so repeated eval runs cost no API calls. */
class CachingEmbeddingModel implements EmbeddingModel {

    private static final Path DIR = Path.of(".eval-cache", "embeddings");

    private final EmbeddingModel delegate;
    int apiCalls;

    CachingEmbeddingModel(EmbeddingModel delegate) {
        this.delegate = delegate;
    }

    @Override
    public String name() {
        return delegate.name();
    }

    @Override
    public List<float[]> embedDocuments(List<EmbeddingTexts.Doc> docs) {
        return cached(docs, d -> "doc|" + d.title() + "|" + d.text(), delegate::embedDocuments);
    }

    @Override
    public List<float[]> embedQueries(List<String> queries) {
        return cached(queries, q -> "query|" + q, delegate::embedQueries);
    }

    /** Serves cached vectors and fetches all misses in one delegate call. */
    private <T> List<float[]> cached(List<T> items, Function<T, String> key, Function<List<T>, List<float[]>> fetch) {
        List<float[]> out = new ArrayList<>(items.size());
        List<T> misses = new ArrayList<>();
        List<Integer> missIdx = new ArrayList<>();

        for (int i = 0; i < items.size(); i++) {
            Path file = file(key.apply(items.get(i)));
            if (Files.exists(file)) {
                out.add(read(file));
            } else {
                out.add(null);
                misses.add(items.get(i));
                missIdx.add(i);
            }
        }

        if (!misses.isEmpty()) {
            apiCalls++;
            List<float[]> fetched = fetch.apply(misses);
            for (int j = 0; j < misses.size(); j++) {
                out.set(missIdx.get(j), fetched.get(j));
                write(file(key.apply(misses.get(j))), fetched.get(j));
            }
        }
        return out;
    }

    private Path file(String key) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest((name() + "|" + key).getBytes(StandardCharsets.UTF_8));
            return DIR.resolve(HexFormat.of().formatHex(hash, 0, 16) + ".bin");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static float[] read(Path file) {
        try {
            return Vectors.fromBytes(Files.readAllBytes(file));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void write(Path file, float[] v) {
        try {
            Files.createDirectories(file.getParent());
            Files.write(file, Vectors.toBytes(v));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
