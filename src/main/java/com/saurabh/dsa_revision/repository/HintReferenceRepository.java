package com.saurabh.dsa_revision.repository;

import com.saurabh.dsa_revision.entity.HintReference;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface HintReferenceRepository extends JpaRepository<HintReference, Long> {

    @Query("SELECT h FROM HintReference h WHERE " +
            "(:tag1 <> '' AND h.tags LIKE %:tag1%) OR " +
            "(:tag2 <> '' AND h.tags LIKE %:tag2%) OR " +
            "(:tag3 <> '' AND h.tags LIKE %:tag3%)")
    List<HintReference> findByAnyTag(@Param("tag1") String tag1,
                                     @Param("tag2") String tag2,
                                     @Param("tag3") String tag3);
}