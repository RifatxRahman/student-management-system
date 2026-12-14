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
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "class_subjects")
@Getter
@Setter
@NoArgsConstructor
public class ClassSubject extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "class_id", nullable = false)
    private SchoolClass schoolClass;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "subject_id", nullable = false)
    private Subject subject;

    @Column(name = "subject_order", nullable = false)
    private int subjectOrder = 0;

    @Column(name = "subject_group", nullable = false, length = 30)
    private String subjectGroup = "COMMON";

    @Column(name = "subject_type", nullable = false, length = 30)
    private String subjectType = "COMPULSORY";

    @Column(name = "full_marks", nullable = false, precision = 6, scale = 2)
    private BigDecimal fullMarks = new BigDecimal("100.00");

    @Column(name = "pass_marks", nullable = false, precision = 6, scale = 2)
    private BigDecimal passMarks = new BigDecimal("33.00");

    @Column(name = "cq_full", precision = 6, scale = 2)
    private BigDecimal cqFull;

    @Column(name = "cq_pass", precision = 6, scale = 2)
    private BigDecimal cqPass;

    @Column(name = "mcq_full", precision = 6, scale = 2)
    private BigDecimal mcqFull;

    @Column(name = "mcq_pass", precision = 6, scale = 2)
    private BigDecimal mcqPass;

    @Column(name = "practical_full", precision = 6, scale = 2)
    private BigDecimal practicalFull;

    @Column(name = "practical_pass", precision = 6, scale = 2)
    private BigDecimal practicalPass;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "combined_pair_subject_id")
    private Subject combinedPairSubject;
}