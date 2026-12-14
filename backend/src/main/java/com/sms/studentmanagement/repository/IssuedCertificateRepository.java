package com.sms.studentmanagement.repository;

import com.sms.studentmanagement.entity.CertificateType;
import com.sms.studentmanagement.entity.IssuedCertificate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

public interface IssuedCertificateRepository extends JpaRepository<IssuedCertificate, Long> {

    // DB-02: সিরিয়াল ও কোড শুরু থেকে লেখা হয়, তাই prefix match — idx_cert_serial index কাজে লাগে।
    // PERF-02: রেজিস্ট্রি পাতা ভাগে আসে; join fetch থাকায় আলাদা countQuery দিতে হয়।
    @Query(value = """
            select c from IssuedCertificate c
            join fetch c.institution
            join fetch c.student
            where (:studentId is null or c.student.id = :studentId)
              and (:certType is null or c.certificateType = :certType)
              and (:q is null
                   or lower(c.studentName) like lower(concat('%', :q, '%'))
                   or c.serialNumber like concat(:q, '%')
                   or c.studentCode like concat(:q, '%'))
            order by c.id desc
            """,
            countQuery = """
            select count(c) from IssuedCertificate c
            where (:studentId is null or c.student.id = :studentId)
              and (:certType is null or c.certificateType = :certType)
              and (:q is null
                   or lower(c.studentName) like lower(concat('%', :q, '%'))
                   or c.serialNumber like concat(:q, '%')
                   or c.studentCode like concat(:q, '%'))
            """)
    Page<IssuedCertificate> searchPage(
            @Param("studentId") Long studentId,
            @Param("certType") CertificateType certType,
            @Param("q") String q,
            Pageable pageable);

    @Query("select c from IssuedCertificate c join fetch c.institution join fetch c.student where c.id = :id")
    Optional<IssuedCertificate> findByIdWithRefs(@Param("id") Long id);

    @Query("select c from IssuedCertificate c join fetch c.institution where c.verificationCode = :code")
    Optional<IssuedCertificate> findByVerificationCodeWithInstitution(@Param("code") String code);

    boolean existsBySerialNumber(String serialNumber);

    // BIZ-03: সিরিয়াল এক atomic statement-এ বাড়ে (নতুন period হলে ১),
    // কারণ LAST_INSERT_ID() connection-ভিত্তিক — তাই transaction বাধ্যতামূলক।
    @Transactional(propagation = Propagation.MANDATORY)
    @Modifying
    @Query(value = "INSERT INTO certificate_sequences (period_key, sequence_value) "
            + "VALUES (:k, LAST_INSERT_ID(1)) "
            + "ON DUPLICATE KEY UPDATE sequence_value = LAST_INSERT_ID(sequence_value + 1)",
            nativeQuery = true)
    void incrementCertificateSequence(@Param("k") String periodKey);

    @Transactional(propagation = Propagation.MANDATORY)
    @Query(value = "SELECT LAST_INSERT_ID()", nativeQuery = true)
    long lastIssuedSequenceValue();

    // ম্যানুয়াল সিরিয়াল অটো ফরম্যাটে হলে counter-কে অন্তত ওই নম্বর পর্যন্ত নেওয়া হয়
    @Transactional(propagation = Propagation.MANDATORY)
    @Modifying
    @Query(value = "INSERT INTO certificate_sequences (period_key, sequence_value) VALUES (:k, :v) "
            + "ON DUPLICATE KEY UPDATE sequence_value = GREATEST(sequence_value, :v)",
            nativeQuery = true)
    void adoptCertificateSequence(@Param("k") String periodKey, @Param("v") int value);

    // preview-এর জন্য শুধু পড়া; কোনো নম্বর খরচ হয় না
    @Query(value = "SELECT sequence_value FROM certificate_sequences WHERE period_key = :k", nativeQuery = true)
    Optional<Integer> findCertificateSequenceValue(@Param("k") String periodKey);
}
