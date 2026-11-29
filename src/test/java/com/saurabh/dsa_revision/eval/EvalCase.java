package com.saurabh.dsa_revision.eval;

import com.saurabh.dsa_revision.entity.Difficulty;
import com.saurabh.dsa_revision.entity.Problem;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;

/** One row of {@code eval/cases.txt}. */
record EvalCase(String title, String topic, Difficulty difficulty,
                List<String> expected, List<String> forbidden) {

    Problem toProblem() {
        Problem p = new Problem();
        p.setTitle(title);
        p.setTopic(topic);
        p.setDifficulty(difficulty);
        return p;
    }

    static List<EvalCase> load() throws IOException {
        try (InputStream in = EvalCase.class.getResourceAsStream("/eval/cases.txt")) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).lines()
                    .map(String::trim)
                    .filter(l -> !l.isEmpty() && !l.startsWith("#"))
                    .map(EvalCase::parse)
                    .toList();
        }
    }

    private static EvalCase parse(String line) {
        String[] f = line.split("\\|", -1);
        if (f.length != 5) throw new IllegalArgumentException("Expected 5 fields: " + line);
        return new EvalCase(f[0].trim(), f[1].trim(), Difficulty.valueOf(f[2].trim()),
                list(f[3]), list(f[4]));
    }

    private static List<String> list(String field) {
        return Arrays.stream(field.split(";")).map(String::trim).filter(s -> !s.isEmpty()).toList();
    }
}
