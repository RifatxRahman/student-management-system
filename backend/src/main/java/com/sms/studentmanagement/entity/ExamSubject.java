package com.sms.studentmanagement.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "exam_subjects")
@Getter
@Setter
@NoArgsConstructor
public class ExamSubject extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "exam_id", nullable = false)
    private Exam exam;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "subject_id", nullable = false)
    private Subject subject;

    @Column(name = "full_marks", nullable = false, precision = 6, scale = 2)
    private BigDecimal fullMarks;

    @Column(name = "pass_marks", nullable = false, precision = 6, scale = 2)
    private BigDecimal passMarks;

    @Column(name = "is_optional", nullable = false)
    private boolean optional;

    @Column(name = "has_components", nullable = false)
    private boolean hasComponents = false;

    @Column(name = "mcq_full", precision = 6, scale = 2)
    private BigDecimal mcqFull;

    @Column(name = "cq_full", precision = 6, scale = 2)
    private BigDecimal cqFull;

    @Column(name = "ca_full", precision = 6, scale = 2)
    private BigDecimal caFull;

    @Column(name = "practical_full", precision = 6, scale = 2)
    private BigDecimal practicalFull;

    @Column(name = "cq_pass", precision = 6, scale = 2)
    private BigDecimal cqPass;

    @Column(name = "mcq_pass", precision = 6, scale = 2)
    private BigDecimal mcqPass;

    @Column(name = "practical_pass", precision = 6, scale = 2)
    private BigDecimal practicalPass;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "combined_pair_subject_id")
    private Subject combinedPairSubject;

    @Column(name = "subject_order", nullable = false)
    private int subjectOrder = 0;

    @Column(name = "exam_date")
    private LocalDate examDate;

    @Column(name = "exam_time", length = 40)
    private String examTime;
}