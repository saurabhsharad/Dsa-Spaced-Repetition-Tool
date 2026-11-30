package com.saurabh.dsa_revision.dto;

import java.util.List;

/**
 * Returned by GET /problems/{id}/hint.
 *
 * @param source  AI (fresh from Gemini), CACHED (saved Gemini hint), or REFERENCE
 *                (Gemini unavailable; taken from the closest similar problem)
 * @param related the similar problems retrieval found
 */
public record HintResponse(int level, int maxLevel, String text, Source source, List<RelatedProblem> related) {

    public enum Source { AI, CACHED, REFERENCE }

    public record RelatedProblem(String name, String difficulty, String tags) {}
}
