package com.sms.studentmanagement.repository;

import com.sms.studentmanagement.entity.CertificateType;
import com.sms.studentmanagement.entity.IssuedCertificate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface IssuedCertificateRepository extends JpaRepository<IssuedCertificate, Long> {

    @Query("""
            select c from IssuedCertificate c
            join fetch c.institution
            join fetch c.student
            where (:studentId is null or c.student.id = :studentId)
              and (:certType is null or c.certificateType = :certType)
              and (:q is null
                   or lower(c.studentName) like lower(concat('%', :q, '%'))
                   or lower(c.serialNumber) like lower(concat('%', :q, '%'))
                   or c.studentCode like concat('%', :q, '%'))
            order by c.id desc
            """)
    List<IssuedCertificate> search(
            @Param("studentId") Long studentId,
            @Param("certType") CertificateType certType,
            @Param("q") String q);

    @Query("select c from IssuedCertificate c join fetch c.institution join fetch c.student where c.id = :id")
    Optional<IssuedCertificate> findByIdWithRefs(@Param("id") Long id);

    @Query("select c from IssuedCertificate c join fetch c.institution where c.verificationCode = :code")
    Optional<IssuedCertificate> findByVerificationCodeWithInstitution(@Param("code") String code);

    boolean existsBySerialNumber(String serialNumber);

    long countBySerialNumberStartingWith(String prefix);
}
