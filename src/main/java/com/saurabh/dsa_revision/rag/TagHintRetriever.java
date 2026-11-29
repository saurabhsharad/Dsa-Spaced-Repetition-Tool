package com.saurabh.dsa_revision.rag;

import com.saurabh.dsa_revision.entity.HintReference;
import com.saurabh.dsa_revision.entity.Problem;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Locale;

/**
 * Baseline retriever: the original tag lookup, reproduced in Java.
 * Matches entries whose tag string contains the problem's topic as a
 * case-insensitive substring (same as MySQL's {@code LIKE %topic%}),
 * with no ranking: results come back in corpus order.
 */
@Component
public class TagHintRetriever implements HintRetriever {

    @Override
    public String name() {
        return "tag-like (baseline)";
    }

    @Override
    public List<HintReference> retrieve(Problem query, List<HintReference> corpus, int k) {
        String topic = query.getTopic() == null ? "" : query.getTopic().trim().toLowerCase(Locale.ROOT);
        if (topic.isEmpty()) return List.of();

        return corpus.stream()
                .filter(h -> h.getTags() != null && h.getTags().toLowerCase(Locale.ROOT).contains(topic))
                .limit(k)
                .toList();
    }
}
