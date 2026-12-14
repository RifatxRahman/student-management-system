package com.sms.studentmanagement.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "issued_certificates")
@Getter
@Setter
@NoArgsConstructor
public class IssuedCertificate extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "institution_id", nullable = false)
    private Institution institution;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false)
    private Student student;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "enrollment_id")
    private Enrollment enrollment;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "exam_result_id")
    private ExamResult examResult;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "certificate_type", nullable = false, length = 40)
    private CertificateType certificateType;

    @Column(name = "serial_number", nullable = false, unique = true, length = 50)
    private String serialNumber;

    @Column(name = "verification_code", nullable = false, unique = true, length = 64)
    private String verificationCode;

    @Column(name = "issue_date", nullable = false)
    private LocalDate issueDate;

    @Column(name = "student_name", nullable = false, length = 120)
    private String studentName;

    @Column(name = "student_code", nullable = false, length = 30)
    private String studentCode;

    @Column(name = "father_name", length = 120)
    private String fatherName;

    @Column(name = "mother_name", length = 120)
    private String motherName;

    @Column(name = "class_name", length = 60)
    private String className;

    @Column(name = "section_name", length = 40)
    private String sectionName;

    @Column(name = "session_name", length = 50)
    private String sessionName;

    @Column(name = "roll_number")
    private Integer rollNumber;

    @Column(name = "exam_name", length = 120)
    private String examName;

    @Column(precision = 3, scale = 2)
    private BigDecimal gpa;

    @Column(length = 10)
    private String grade;

    @Column(name = "date_of_birth")
    private LocalDate dateOfBirth;

    @Column(length = 255)
    private String address;

    @Column(name = "due_amount_at_issue", nullable = false, precision = 10, scale = 2)
    private BigDecimal dueAmountAtIssue = BigDecimal.ZERO;

    @Column(name = "dues_cleared", nullable = false)
    private boolean duesCleared = true;

    @Column(name = "rendered_body", nullable = false, columnDefinition = "TEXT")
    private String renderedBody;

    @Column(length = 255)
    private String remarks;

    @Column(name = "issued_by", nullable = false, length = 80)
    private String issuedBy;

    @Column(nullable = false)
    private boolean revoked = false;

    @Column(name = "revoked_reason", length = 255)
    private String revokedReason;
}
