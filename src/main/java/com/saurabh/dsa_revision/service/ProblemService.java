package com.saurabh.dsa_revision.service;

import com.saurabh.dsa_revision.entity.Difficulty;
import com.saurabh.dsa_revision.entity.Problem;
import com.saurabh.dsa_revision.entity.Revision;
import com.saurabh.dsa_revision.entity.RevisionStatus;
import com.saurabh.dsa_revision.repository.ProblemRepository;
import com.saurabh.dsa_revision.repository.RevisionRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class ProblemService {

    @Autowired
    private ProblemRepository problemRepository;

    @Autowired
    private RevisionRepository revisionRepository;

    // Save a new problem and auto-create its revision entry
    public Problem addProblem(Problem problem) {
        Problem savedProblem = problemRepository.save(problem);

        Revision revision = new Revision();
        revision.setProblem(savedProblem);
        revision.setStatus(RevisionStatus.NEW);
        revision.setRepetitionCount(0);
        revision.setIntervalDays(0);
        revision.setNextDueDate(LocalDateTime.now().plusDays(1)); // due tommorow
        revisionRepository.save(revision);

        return savedProblem;
    }

    // Get all problems
    public List<Problem> getAllProblems() {
        return problemRepository.findAll();
    }

    // Get a single problem by id
    public Problem getProblemById(Long id) {
        return problemRepository.findById(id).orElseThrow();
    }

    // Get all problems due today or earlier
    public List<Revision> getDueToday() {
        return revisionRepository.findByNextDueDateBefore(
                LocalDateTime.now().toLocalDate().atTime(23, 59, 59)
        );
    }

    // Core spaced repetition logic
    public void processRevision(Long revisionId, boolean solved) {
        Revision revision = revisionRepository.findById(revisionId).orElseThrow();
        Difficulty difficulty = revision.getProblem().getDifficulty();

        if (!solved) {
            revision.setRepetitionCount(0);
            revision.setIntervalDays(1);
            revision.setNextDueDate(LocalDateTime.now().plusDays(1));
            revision.setStatus(RevisionStatus.LEARNING);
        } else {
            int count = revision.getRepetitionCount();
            int newInterval = getInterval(difficulty, count+1);
            revision.setIntervalDays(newInterval);
            revision.setRepetitionCount(count + 1);
            revision.setNextDueDate(LocalDateTime.now().plusDays(newInterval));
            revision.setStatus(count == 0 ? RevisionStatus.LEARNING : RevisionStatus.REVIEWING);
        }

        revision.setLastAttempted(LocalDateTime.now());
        revisionRepository.save(revision);
    }

    // Fixed interval sequences per difficulty
    private int getInterval(Difficulty difficulty, int repetitionCount) {
        int[] easySequence   = {1, 4, 10, 20};
        int[] mediumSequence = {1, 3, 7, 14};
        int[] hardSequence   = {1, 2, 5, 10};

        int[] sequence = switch (difficulty) {
            case EASY   -> easySequence;
            case MEDIUM -> mediumSequence;
            case HARD   -> hardSequence;
        };

        int index = Math.min(repetitionCount, sequence.length - 1);
        return sequence[index];
    }
}