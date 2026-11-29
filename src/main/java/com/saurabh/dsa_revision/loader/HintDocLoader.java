package com.saurabh.dsa_revision.loader;

import com.saurabh.dsa_revision.entity.HintReference;
import com.saurabh.dsa_revision.rag.CorpusEmbedder;
import com.saurabh.dsa_revision.rag.EmbeddingModel;
import com.saurabh.dsa_revision.repository.HintReferenceRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

@Component
public class HintDocLoader implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(HintDocLoader.class);

    private final HintReferenceRepository repo;
    private final EmbeddingModel embeddingModel;

    public HintDocLoader(HintReferenceRepository repo, EmbeddingModel embeddingModel) {
        this.repo = repo;
        this.embeddingModel = embeddingModel;
    }

    @Override
    public void run(String... args) throws Exception {
        if (repo.count() == 0) {
            repo.saveAll(loadClasspathCorpus());
            log.info("Loaded {} hint reference entries.", repo.count());
        }
        embedCorpus();
    }

    /**
     * Computes embeddings for entries that don't have one yet (or were embedded with another model).
     * Failure is non-fatal: the app still starts and retrieval falls back to tag matching.
     */
    private void embedCorpus() {
        try {
            var updated = CorpusEmbedder.embedMissing(repo.findAll(), embeddingModel);
            if (!updated.isEmpty()) {
                repo.saveAll(updated);
                log.info("Embedded {} hint reference entries with {}.", updated.size(), embeddingModel.name());
            }
        } catch (Exception e) {
            log.warn("Could not embed hint corpus ({}); retrieval will fall back to tag matching.", e.getMessage());
        }
    }

    /** Reads and parses {@code hints.txt} from the classpath. */
    public static List<HintReference> loadClasspathCorpus() throws IOException {
        try (InputStream in = new ClassPathResource("hints.txt").getInputStream()) {
            return parse(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        }
    }

    /** Parses the {@code ===}-separated hint format into entries (ids unset). */
    public static List<HintReference> parse(String content) {
        List<HintReference> entries = new ArrayList<>();

        for (String block : content.split("===")) {
            block = block.trim();
            if (block.isEmpty()) continue;

            HintReference entry = new HintReference();
            for (String line : block.split("\n")) {
                line = line.trim();
                if (line.startsWith("Problem:")) entry.setProblemName(line.substring(8).trim());
                else if (line.startsWith("Difficulty:")) entry.setDifficulty(line.substring(11).trim());
                else if (line.startsWith("Tags:")) entry.setTags(line.substring(5).trim());
                else if (line.startsWith("Hint:")) entry.setHintText(line.substring(5).trim());
                else if (line.startsWith("Solution:")) entry.setSolutionText(line.substring(9).trim());
            }

            if (entry.getProblemName() != null) entries.add(entry);
        }
        return entries;
    }
}
