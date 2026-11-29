package com.saurabh.dsa_revision.rag;

import com.saurabh.dsa_revision.entity.HintReference;
import com.saurabh.dsa_revision.entity.Problem;

import java.util.List;

/**
 * Finds reference problems similar to the one the user is stuck on.
 * Implementations are pure functions over the corpus, so the same evaluation
 * can measure any retrieval strategy without a database.
 */
public interface HintRetriever {

    /** Short name used in evaluation reports. */
    String name();

    List<HintReference> retrieve(Problem query, List<HintReference> corpus, int k);
}
