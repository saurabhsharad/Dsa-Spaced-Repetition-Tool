package com.saurabh.dsa_revision.service;

import com.saurabh.dsa_revision.client.GeminiClient;
import com.saurabh.dsa_revision.entity.HintReference;
import com.saurabh.dsa_revision.entity.Problem;
import com.saurabh.dsa_revision.rag.HintPromptBuilder;
import com.saurabh.dsa_revision.rag.HintRetriever;
import com.saurabh.dsa_revision.repository.HintReferenceRepository;
import com.saurabh.dsa_revision.repository.ProblemRepository;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class HintService {

    static final int TOP_K = 3;

    private final HintReferenceRepository hintReferenceRepository;
    private final ProblemRepository problemRepository;
    private final HintRetriever retriever;
    private final GeminiClient gemini;

    public HintService(HintReferenceRepository hintReferenceRepository,
                       ProblemRepository problemRepository,
                       HintRetriever retriever,
                       GeminiClient gemini) {
        this.hintReferenceRepository = hintReferenceRepository;
        this.problemRepository = problemRepository;
        this.retriever = retriever;
        this.gemini = gemini;
    }

    public String generateHint(Long problemId) {
        Problem problem = problemRepository.findById(problemId)
                .orElseThrow(() -> new RuntimeException("Problem not found"));

        List<HintReference> similar = retriever.retrieve(problem, hintReferenceRepository.findAll(), TOP_K);
        return gemini.generate(HintPromptBuilder.build(problem, similar));
    }
}
