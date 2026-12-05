package com.saurabh.dsa_revision.client;

import com.saurabh.dsa_revision.dto.GeminiRequest;
import com.saurabh.dsa_revision.dto.GeminiResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.List;

@Component
public class GeminiClient {

    private static final String BASE_URL = "https://generativelanguage.googleapis.com/v1beta/models/";

    // Generation with thinking can take ~20 s; embeddings are quick.
    private final RestClient restClient = GeminiHttp.restClient(Duration.ofSeconds(45));
    private final String apiKey;
    private final String model;

    public GeminiClient(@Value("${gemini.api.key}") String apiKey,
                        @Value("${gemini.model:gemini-3.6-flash}") String model) {
        this.apiKey = apiKey;
        this.model = model;
    }

    public String generate(String prompt) {
        if (apiKey == null || apiKey.isBlank()) throw new IllegalStateException("GEMINI_API_KEY is not set");
        var requestBody = new GeminiRequest(List.of(
                new GeminiRequest.Content(List.of(new GeminiRequest.Part(prompt)))));

        var response = restClient.post()
                .uri(BASE_URL + model + ":generateContent")
                .header("x-goog-api-key", apiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestBody)
                .retrieve()
                .body(GeminiResponse.class);

        return response.candidates().get(0).content().parts().get(0).text();
    }
}
