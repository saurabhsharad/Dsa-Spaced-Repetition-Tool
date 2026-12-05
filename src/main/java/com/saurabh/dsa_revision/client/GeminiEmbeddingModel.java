package com.saurabh.dsa_revision.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.saurabh.dsa_revision.rag.EmbeddingModel;
import com.saurabh.dsa_revision.rag.EmbeddingTexts;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.ArrayList;
import java.time.Duration;
import java.util.List;

/**
 * Gemini embeddings via the batchEmbedContents endpoint.
 * Uses the model's default output size (3072 dims, already normalised).
 * gemini-embedding-2 has no task-type field, so documents and queries are marked
 * with the text prefixes Google recommends for retrieval instead.
 */
@Component
public class GeminiEmbeddingModel implements EmbeddingModel {

    private static final String BASE_URL = "https://generativelanguage.googleapis.com/v1beta/models/";
    private static final int MAX_BATCH = 50;

    // Generation with thinking can take ~20 s; embeddings are quick.
    private final RestClient restClient = GeminiHttp.restClient(Duration.ofSeconds(15));
    private final String apiKey;
    private final String model;

    public GeminiEmbeddingModel(@Value("${gemini.api.key}") String apiKey,
                                @Value("${gemini.embedding.model:gemini-embedding-2}") String model) {
        this.apiKey = apiKey;
        this.model = model;
    }

    @Override
    public String name() {
        return model;
    }

    @Override
    public List<float[]> embedDocuments(List<EmbeddingTexts.Doc> docs) {
        return embed(docs.stream()
                .map(d -> "title: %s | text: %s".formatted(d.title() == null ? "none" : d.title(), d.text()))
                .toList());
    }

    @Override
    public List<float[]> embedQueries(List<String> queries) {
        return embed(queries.stream().map(q -> "task: search result | query: " + q).toList());
    }

    private List<float[]> embed(List<String> texts) {
        if (apiKey == null || apiKey.isBlank()) throw new IllegalStateException("GEMINI_API_KEY is not set");
        List<float[]> out = new ArrayList<>(texts.size());
        for (int from = 0; from < texts.size(); from += MAX_BATCH) {
            List<String> chunk = texts.subList(from, Math.min(from + MAX_BATCH, texts.size()));
            var body = new BatchRequest(chunk.stream()
                    .map(t -> new BatchRequest.Item("models/" + model,
                            new BatchRequest.Content(List.of(new BatchRequest.Part(t)))))
                    .toList());

            BatchResponse response = restClient.post()
                    .uri(BASE_URL + model + ":batchEmbedContents")
                    .header("x-goog-api-key", apiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(BatchResponse.class);

            if (response == null || response.embeddings() == null || response.embeddings().size() != chunk.size()) {
                throw new IllegalStateException("Embedding response did not match request size");
            }
            for (BatchResponse.Embedding e : response.embeddings()) {
                float[] v = new float[e.values().size()];
                for (int i = 0; i < v.length; i++) v[i] = e.values().get(i);
                out.add(v);
            }
        }
        return out;
    }

    record BatchRequest(List<Item> requests) {
        record Item(String model, Content content) {}
        record Content(List<Part> parts) {}
        record Part(String text) {}
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record BatchResponse(List<Embedding> embeddings) {
        @JsonIgnoreProperties(ignoreUnknown = true)
        record Embedding(List<Float> values) {}
    }
}
