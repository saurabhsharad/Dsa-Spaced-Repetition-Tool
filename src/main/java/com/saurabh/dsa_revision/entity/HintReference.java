package com.saurabh.dsa_revision.entity;

import jakarta.persistence.*;
import lombok.Data;
import lombok.ToString;

@Entity
@Table(name = "hint_reference")
@Data
public class HintReference {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String problemName;

    @Column(nullable = false, length = 10)
    private String difficulty;

    @Column(nullable = false)
    private String tags; // comma-separated, e.g. "array,hashmap"

    @Column(columnDefinition = "TEXT", nullable = false)
    private String hintText;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String solutionText;

    /** Embedding vector as little-endian float32 bytes (see rag.Vectors). */
    @ToString.Exclude
    @Column(columnDefinition = "MEDIUMBLOB")
    private byte[] embedding;

    /** Which embedding model produced {@link #embedding}; re-embedded when the model changes. */
    private String embeddingModel;
}
