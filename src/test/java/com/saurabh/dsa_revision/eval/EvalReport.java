package com.saurabh.dsa_revision.eval;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Prints a report and saves it under target/eval/ so runs can be compared. */
final class EvalReport {

    private EvalReport() {}

    static void publish(String fileName, String markdown) throws IOException {
        System.out.println("\n" + markdown);
        Path out = Path.of("target", "eval", fileName);
        Files.createDirectories(out.getParent());
        Files.writeString(out, markdown);
        System.out.println("Report written to " + out.toAbsolutePath());
    }

    static String slug(String s) {
        return s.toLowerCase().replaceAll("[^a-z0-9]+", "-").replaceAll("(^-|-$)", "");
    }
}
