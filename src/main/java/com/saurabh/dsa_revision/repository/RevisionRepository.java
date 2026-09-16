package com.saurabh.dsa_revision.repository;

import com.saurabh.dsa_revision.entity.Revision;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface RevisionRepository extends JpaRepository<Revision, Long> {
    List<Revision> findByNextDueDateBefore(LocalDateTime dateTime);
}