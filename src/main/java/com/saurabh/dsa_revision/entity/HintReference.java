package com.saurabh.dsa_revision.entity;

import jakarta.persistence.*;
import lombok.Data;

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
}