package com.saurabh.dsa_revision.service;

import com.saurabh.dsa_revision.client.GeminiClient;
import com.saurabh.dsa_revision.dto.HintResponse;
import com.saurabh.dsa_revision.dto.HintResponse.RelatedProblem;
import com.saurabh.dsa_revision.dto.HintResponse.Source;
import com.saurabh.dsa_revision.entity.GeneratedHint;
import com.saurabh.dsa_revision.entity.HintReference;
import com.saurabh.dsa_revision.entity.Problem;
import com.saurabh.dsa_revision.rag.HintPromptBuilder;
import com.saurabh.dsa_revision.rag.HintRetriever;
import com.saurabh.dsa_revision.repository.GeneratedHintRepository;
import com.saurabh.dsa_revision.repository.HintReferenceRepository;
import com.saurabh.dsa_revision.repository.ProblemRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Hints in three levels (nudge, key insight, approach outline).
 *
 * Gemini hints are saved per problem and level, so asking again costs no API call.
 * If Gemini fails (quota, network, bad key) the user gets the reference hint of the
 * closest similar problem instead of an error; fallbacks aren't saved, so the next
 * request tries Gemini again.
 */
@Service
public class HintService {

    static final int TOP_K = 3;
    private static final Logger log = LoggerFactory.getLogger(HintService.class);

    private final HintReferenceRepository hintReferenceRepository;
    private final ProblemRepository problemRepository;
    private final GeneratedHintRepository generatedHintRepository;
    private final HintRetriever retriever;
    private final GeminiClient gemini;

    public HintService(HintReferenceRepository hintReferenceRepository,
                       ProblemRepository problemRepository,
                       GeneratedHintRepository generatedHintRepository,
                       HintRetriever retriever,
                       GeminiClient gemini) {
        this.hintReferenceRepository = hintReferenceRepository;
        this.problemRepository = problemRepository;
        this.generatedHintRepository = generatedHintRepository;
        this.retriever = retriever;
        this.gemini = gemini;
    }

    public HintResponse getHint(Long problemId, int requestedLevel) {
        int level = Math.clamp(requestedLevel, 1, HintPromptBuilder.MAX_LEVEL);
        Problem problem = problemRepository.findById(problemId)
                .orElseThrow(() -> new IllegalArgumentException("Problem not found: " + problemId));
        List<HintReference> similar = retrieve(problem);

        var cached = generatedHintRepository.findByProblemIdAndLevel(problemId, level);
        if (cached.isPresent()) {
            return response(level, cached.get().getText(), Source.CACHED, similar);
        }

        List<String> previous = generatedHintRepository
                .findByProblemIdAndLevelLessThanOrderByLevelAsc(problemId, level).stream()
                .map(GeneratedHint::getText)
                .toList();

        try {
            String text = gemini.generate(HintPromptBuilder.build(problem, similar, level, previous)).trim();
            if (text.isEmpty()) throw new IllegalStateException("empty response");

            GeneratedHint hint = new GeneratedHint();
            hint.setProblem(problem);
            hint.setLevel(level);
            hint.setText(text);
            generatedHintRepository.save(hint);
            return response(level, text, Source.AI, similar);
        } catch (RuntimeException e) {
            log.warn("Gemini hint failed for problem {} level {} ({}); using reference fallback.",
                    problemId, level, e.getMessage());
            return response(level, fallback(level, similar), Source.REFERENCE, similar);
        }
    }

    /** Similar reference problems, for the "Related problems" section. */
    public List<RelatedProblem> relatedProblems(Long problemId) {
        Problem problem = problemRepository.findById(problemId)
                .orElseThrow(() -> new IllegalArgumentException("Problem not found: " + problemId));
        return toRelated(retrieve(problem));
    }

    private List<HintReference> retrieve(Problem problem) {
        return retriever.retrieve(problem, hintReferenceRepository.findAll(), TOP_K);
    }

    /** A useful hint built only from the corpus, for when Gemini is unavailable. */
    static String fallback(int level, List<HintReference> similar) {
        if (similar.isEmpty()) {
            return "Hints are unavailable right now. Try working through a small example by hand "
                    + "and notice which work you repeat. That repetition is usually what to optimise.";
        }
        HintReference top = similar.get(0);
        return switch (level) {
            case 1 -> "A similar problem, %s, starts from this question: %s"
                    .formatted(top.getProblemName(), top.getHintText());
            case 2 -> "Problems like this (%s) are usually solved with: %s."
                    .formatted(similar.stream().map(HintReference::getProblemName).collect(Collectors.joining(", ")),
                            top.getTags());
            default -> "Here is how the similar problem %s is solved, so adapt it to yours: %s"
                    .formatted(top.getProblemName(), top.getSolutionText());
        };
    }

    private static HintResponse response(int level, String text, Source source, List<HintReference> similar) {
        return new HintResponse(level, HintPromptBuilder.MAX_LEVEL, text, source, toRelated(similar));
    }

    private static List<RelatedProblem> toRelated(List<HintReference> similar) {
        return similar.stream()
                .map(h -> new RelatedProblem(h.getProblemName(), h.getDifficulty(), h.getTags()))
                .toList();
    }
}
