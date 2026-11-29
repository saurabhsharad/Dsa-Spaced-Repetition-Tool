package com.saurabh.dsa_revision.rag;

import com.saurabh.dsa_revision.entity.HintReference;
import com.saurabh.dsa_revision.entity.Problem;

import java.util.List;
import java.util.stream.Collectors;

public final class HintPromptBuilder {

    private HintPromptBuilder() {}

    public static String build(Problem problem, List<HintReference> similar) {
        String context = similar.stream()
                .map(h -> "Problem: " + h.getProblemName() +
                        "\nHint approach: " + h.getHintText())
                .collect(Collectors.joining("\n\n"));

        return """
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
    }
}
