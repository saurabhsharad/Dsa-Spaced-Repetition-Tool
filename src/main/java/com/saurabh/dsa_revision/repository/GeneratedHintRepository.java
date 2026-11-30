package com.saurabh.dsa_revision.repository;

import com.saurabh.dsa_revision.entity.GeneratedHint;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface GeneratedHintRepository extends JpaRepository<GeneratedHint, Long> {

    Optional<GeneratedHint> findByProblemIdAndLevel(Long problemId, int level);

    List<GeneratedHint> findByProblemIdAndLevelLessThanOrderByLevelAsc(Long problemId, int level);
}
