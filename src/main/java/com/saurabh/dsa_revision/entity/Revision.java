package com.saurabh.dsa_revision.entity;

import jakarta.persistence.*;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@Entity
@Table(name = "revision")
public class Revision {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne
    @JoinColumn(name = "problem_id", nullable = false)
    private Problem problem;

    @Column(nullable = false)
    @Enumerated(EnumType.STRING)
    private RevisionStatus status;

    @Column(nullable = false)
    private int repetitionCount = 0;

    @Column(nullable = false)
    private int intervalDays = 0;

    private LocalDateTime lastAttempted;

    @Column(nullable = false)
    private LocalDateTime nextDueDate;
}