package com.saurabh.dsa_revision.service;

import com.saurabh.dsa_revision.dto.GeminiRequest;
import com.saurabh.dsa_revision.dto.GeminiResponse;
import com.saurabh.dsa_revision.entity.HintReference;
import com.saurabh.dsa_revision.entity.Problem;
import com.saurabh.dsa_revision.repository.HintReferenceRepository;
import com.saurabh.dsa_revision.repository.ProblemRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.stream.Collectors;

@Service
public class HintService {

    private final HintReferenceRepository hintReferenceRepository;
    private final ProblemRepository problemRepository;
    private final RestClient restClient;

    @Value("${gemini.api.key}")
    private String geminiApiKey;

    public HintService(HintReferenceRepository hintReferenceRepository,
                       ProblemRepository problemRepository) {
        this.hintReferenceRepository = hintReferenceRepository;
        this.problemRepository = problemRepository;
        this.restClient = RestClient.create();
    }

    public String generateHint(Long problemId) {
        Problem problem = problemRepository.findById(problemId)
                .orElseThrow(() -> new RuntimeException("Problem not found"));

        // Problem only has a single "topic" field, not comma-separated tags —
        // use it as the primary match, pass empty strings for the other two slots
        String tag1 = problem.getTopic() != null ? problem.getTopic().trim() : "";
        String tag2 = "";
        String tag3 = "";

        List<HintReference> similar = hintReferenceRepository.findByAnyTag(tag1, tag2, tag3);

        String context = similar.stream()
                .limit(3)
                .map(h -> "Problem: " + h.getProblemName() +
                        "\nHint approach: " + h.getHintText())
                .collect(Collectors.joining("\n\n"));

        String prompt = """
                You are a Socratic coding tutor. A student is stuck on this problem:
                Problem: %s
                Difficulty: %s
                Topic: %s

                Here are similar problems and how their hints were approached:
                %s

                Give the student a short Socratic hint — a guiding question or nudge —
                for their CURRENT problem. Do NOT reveal the algorithm name or full solution.
                Keep it to 2-3 sentences.
                """.formatted(problem.getTitle(), problem.getDifficulty().name(), problem.getTopic(), context);

        return callGemini(prompt);
    }

    private String callGemini(String prompt) {
        String url = "https://generativelanguage.googleapis.com/v1beta/models/gemini-3.6-flash:generateContent?key=" + geminiApiKey;

        var requestBody = new GeminiRequest(
                List.of(new GeminiRequest.Content(
                        List.of(new GeminiRequest.Part(prompt))
                ))
        );

        var response = restClient.post()
                .uri(url)
                .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                .body(requestBody)
                .retrieve()
                .body(GeminiResponse.class);

        return response.candidates().get(0).content().parts().get(0).text();
    }
}