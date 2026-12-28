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
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.SQLRestriction;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "students")
@SQLRestriction("deleted_at IS NULL")
@Getter
@Setter
@NoArgsConstructor
public class Student extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "student_code", nullable = false, length = 20)
    private String studentCode;

    @Column(name = "full_name", nullable = false, length = 100)
    private String fullName;

    @Column(name = "date_of_birth", nullable = false)
    private LocalDate dateOfBirth;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 10)
    private Gender gender;

    @Column(length = 20)
    private String phone;

    @Column(length = 255)
    private String address;

    @Column(name = "admission_date", nullable = false)
    private LocalDate admissionDate;

    @Column(name = "photo_path", length = 255)
    private String photoPath;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private StudentStatus status = StudentStatus.ACTIVE;

    @Column(name = "deleted_at")
    private Instant deletedAt;

    @Column(name = "full_name_en", length = 120)
    private String fullNameEn;

    @Column(name = "birth_reg_no", length = 30)
    private String birthRegNo;

    @Column(length = 30)
    private String religion;

    @Column(name = "blood_group", length = 10)
    private String bloodGroup;

    @Column(name = "father_name", length = 100)
    private String fatherName;

    @Column(name = "father_nid", length = 30)
    private String fatherNid;

    @Column(name = "father_occupation", length = 80)
    private String fatherOccupation;

    @Column(name = "father_phone", length = 30)
    private String fatherPhone;

    @Column(name = "mother_name", length = 100)
    private String motherName;

    @Column(name = "mother_nid", length = 30)
    private String motherNid;

    @Column(name = "mother_occupation", length = 80)
    private String motherOccupation;

    @Column(name = "mother_phone", length = 30)
    private String motherPhone;

    @Column(name = "admission_type", length = 30)
    private String admissionType;

    @Column(name = "previous_school", length = 200)
    private String previousSchool;

    @Column(name = "tc_number", length = 50)
    private String tcNumber;

    @Column(name = "extra_json", columnDefinition = "LONGTEXT")
    private String extraJson;

    /** শিক্ষার্থীর নিজের পোর্টাল লগইন (ইউজারনেম = সাধারণত শিক্ষার্থী আইডি)। */
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;
}