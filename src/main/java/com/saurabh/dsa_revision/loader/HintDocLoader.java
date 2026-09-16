package com.saurabh.dsa_revision.loader;

import com.saurabh.dsa_revision.entity.HintReference;
import com.saurabh.dsa_revision.repository.HintReferenceRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

@Component
public class HintDocLoader implements CommandLineRunner {

    private final HintReferenceRepository repo;

    public HintDocLoader(HintReferenceRepository repo) {
        this.repo = repo;
    }

    @Override
    public void run(String... args) throws Exception {
        if (repo.count() > 0) return; // already loaded, skip

        ClassPathResource resource = new ClassPathResource("hints.txt");
        String content = new String(resource.getInputStream().readAllBytes(), StandardCharsets.UTF_8);

        String[] blocks = content.split("===");

        for (String block : blocks) {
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

            if (entry.getProblemName() != null) {
                repo.save(entry);
            }
        }

        System.out.println("Loaded " + repo.count() + " hint reference entries.");
    }
}