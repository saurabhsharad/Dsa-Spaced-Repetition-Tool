package com.saurabh.dsa_revision.client;

import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.time.Duration;

/**
 * RestClient with timeouts for Gemini calls. Without them a call waits as long as Google keeps
 * the connection open (a 503 under load once took 95 s); with them the caller's fallback
 * (tag retrieval, reference hint) kicks in within a bounded time.
 */
final class GeminiHttp {

    private GeminiHttp() {}

    static RestClient restClient(Duration readTimeout) {
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(5));
        factory.setReadTimeout(readTimeout);
        return RestClient.builder().requestFactory(factory).build();
    }
}
