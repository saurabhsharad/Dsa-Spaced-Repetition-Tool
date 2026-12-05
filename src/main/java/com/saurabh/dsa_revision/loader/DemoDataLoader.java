package com.saurabh.dsa_revision.loader;

import com.saurabh.dsa_revision.entity.Difficulty;
import com.saurabh.dsa_revision.entity.Problem;
import com.saurabh.dsa_revision.repository.ProblemRepository;
import com.saurabh.dsa_revision.repository.RevisionRepository;
import com.saurabh.dsa_revision.service.ProblemService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Demo mode (DEMO_MODE=true) for the public deployment, which has no user accounts:
 *   - seeds sample problems the first time the database is empty
 *   - on every start, marks all revisions as due, so visitors always have problems to try
 *     (the free host restarts the app after it sleeps, which keeps the dashboard populated)
 * The sample problems are not in the reference corpus, so retrieval has to find related ones.
 */
@Component
@ConditionalOnProperty(name = "demo.mode", havingValue = "true")
public class DemoDataLoader implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataLoader.class);

    private record Sample(String title, String topic, Difficulty difficulty, String slug, String notes) {}

    private static final List<Sample> SAMPLES = List.of(
            new Sample("3Sum", "Two Pointers", Difficulty.MEDIUM, "3sum", "sorting helps? avoid duplicate triplets"),
            new Sample("Container With Most Water", "two-pointers", Difficulty.MEDIUM, "container-with-most-water", "brute force O(n^2) too slow"),
            new Sample("Minimum Window Substring", "Sliding Window", Difficulty.HARD, "minimum-window-substring", "need counts of chars in t"),
            new Sample("Search in Rotated Sorted Array", "Binary Search", Difficulty.MEDIUM, "search-in-rotated-sorted-array", "sorted but rotated, need O(log n)"),
            new Sample("House Robber", "DP", Difficulty.MEDIUM, "house-robber", "cannot rob adjacent houses"),
            new Sample("Course Schedule", "Graphs", Difficulty.MEDIUM, "course-schedule", "prerequisites form a graph, detect cycle?"),
            new Sample("Kth Largest Element in an Array", "Heap / Priority Queue", Difficulty.MEDIUM, "kth-largest-element-in-an-array", "sorting works but O(n log n)"),
            new Sample("Daily Temperatures", "Stack", Difficulty.MEDIUM, "daily-temperatures", "for each day find next warmer day"),
            new Sample("Product of Array Except Self", "Arrays", Difficulty.MEDIUM, "product-of-array-except-self", "no division allowed"),
            new Sample("Validate Binary Search Tree", "Trees", Difficulty.MEDIUM, "validate-binary-search-tree", "checking only children is not enough"));

    private final ProblemRepository problemRepository;
    private final RevisionRepository revisionRepository;
    private final ProblemService problemService;

    public DemoDataLoader(ProblemRepository problemRepository, RevisionRepository revisionRepository,
                          ProblemService problemService) {
        this.problemRepository = problemRepository;
        this.revisionRepository = revisionRepository;
        this.problemService = problemService;
    }

    @Override
    public void run(String... args) {
        if (problemRepository.count() == 0) {
            for (Sample s : SAMPLES) {
                Problem p = new Problem();
                p.setTitle(s.title());
                p.setTopic(s.topic());
                p.setDifficulty(s.difficulty());
                p.setLink("https://leetcode.com/problems/" + s.slug());
                p.setNotes(s.notes());
                problemService.addProblem(p);
            }
            log.info("Demo mode: seeded {} sample problems.", SAMPLES.size());
        }

        var revisions = revisionRepository.findAll();
        LocalDateTime due = LocalDateTime.now().minusHours(1);
        revisions.forEach(r -> r.setNextDueDate(due));
        revisionRepository.saveAll(revisions);
        log.info("Demo mode: marked {} revisions as due.", revisions.size());
    }
}
