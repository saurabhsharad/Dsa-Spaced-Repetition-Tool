package com.saurabh.dsa_revision.rag;

import com.saurabh.dsa_revision.entity.HintReference;
import com.saurabh.dsa_revision.entity.Problem;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Prompts for the three hint levels:
 *   1. Nudge        - a Socratic question, no technique named (the original prompt, unchanged)
 *   2. Key insight  - the core observation, and the general technique may be named
 *   3. Approach     - a step-by-step outline of the approach, still no code
 *
 * Higher levels see the hints already given so they build on them, not repeat them.
 */
public final class HintPromptBuilder {

    public static final int MAX_LEVEL = 3;

    private HintPromptBuilder() {}

    /** Level 1 with no earlier hints: the original prompt, kept byte-identical so evals stay comparable. */
    public static String build(Problem problem, List<HintReference> similar) {
        return build(problem, similar, 1, List.of());
    }

    public static String build(Problem problem, List<HintReference> similar, int level, List<String> previousHints) {
        if (level == 1 && previousHints.isEmpty()) {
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
                    """.formatted(problem.getTitle(), problem.getDifficulty().name(), problem.getTopic(), context(similar));
        }

        String instruction = switch (level) {
            case 1 -> """
                    Give the student a short Socratic hint — a guiding question or nudge —
                    for their CURRENT problem. Do NOT reveal the algorithm name or full solution.
                    Keep it to 2-3 sentences.""";
            case 2 -> """
                    The earlier hint was not enough. Now state the KEY INSIGHT for their CURRENT problem:
                    the one observation that unlocks it. You may name the general technique
                    (e.g. "two pointers", "prefix sums"), but do not describe the full algorithm.
                    Keep it to 2-3 sentences.""";
            default -> """
                    The student is still stuck. Give a short step-by-step OUTLINE of an efficient approach
                    for their CURRENT problem (3-5 numbered steps), plus its time complexity.
                    Do NOT write code.""";
        };

        String previous = previousHints.isEmpty() ? "(none)" : previousHints.stream()
                .map(h -> "- " + h.replace("\n", " "))
                .collect(Collectors.joining("\n"));

        return """
                You are a Socratic coding tutor. A student is stuck on this problem:
                Problem: %s
                Difficulty: %s
                Topic: %s

                Here are similar problems and how their hints were approached:
                %s

                Hints already given to the student (build on these, don't repeat them):
                %s

                %s
                """.formatted(problem.getTitle(), problem.getDifficulty().name(), problem.getTopic(),
                context(similar), previous, instruction);
    }

    private static String context(List<HintReference> similar) {
        return similar.stream()
                .map(h -> "Problem: " + h.getProblemName() +
                        "\nHint approach: " + h.getHintText())
                .collect(Collectors.joining("\n\n"));
    }
}
