package com.sms.studentmanagement.repository;

import com.sms.studentmanagement.entity.StudentWaiver;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StudentWaiverRepository extends JpaRepository<StudentWaiver, Long> {

    @Query("SELECT sw FROM StudentWaiver sw JOIN FETCH sw.student JOIN FETCH sw.session JOIN FETCH sw.feeHead WHERE sw.student.id = :studentId AND sw.session.id = :sessionId AND sw.active = true")
    List<StudentWaiver> findActiveByStudentAndSession(@Param("studentId") Long studentId, @Param("sessionId") Long sessionId);

    @Query("SELECT sw FROM StudentWaiver sw JOIN FETCH sw.student JOIN FETCH sw.session JOIN FETCH sw.feeHead WHERE sw.student.id = :studentId ORDER BY sw.id DESC")
    List<StudentWaiver> findByStudentId(@Param("studentId") Long studentId);

    @Query("SELECT sw FROM StudentWaiver sw JOIN FETCH sw.student JOIN FETCH sw.session JOIN FETCH sw.feeHead WHERE sw.session.id = :sessionId ORDER BY sw.id DESC")
    List<StudentWaiver> findBySessionId(@Param("sessionId") Long sessionId);

    // PERF-02: ওয়েভার তালিকা পাতা ভাগে। studentId আর sessionId দুটোই দিলে আগের মতো
    // শুধু সক্রিয় ওয়েভার আসে (activeOnly = true)।
    @Query(value = """
            select sw from StudentWaiver sw
            join fetch sw.student
            join fetch sw.session
            join fetch sw.feeHead
            where (:studentId is null or sw.student.id = :studentId)
              and (:sessionId is null or sw.session.id = :sessionId)
              and (:activeOnly = false or sw.active = true)
            order by sw.id desc
            """,
            countQuery = """
            select count(sw) from StudentWaiver sw
            where (:studentId is null or sw.student.id = :studentId)
              and (:sessionId is null or sw.session.id = :sessionId)
              and (:activeOnly = false or sw.active = true)
            """)
    Page<StudentWaiver> searchPage(
            @Param("studentId") Long studentId,
            @Param("sessionId") Long sessionId,
            @Param("activeOnly") boolean activeOnly,
            Pageable pageable);

    Optional<StudentWaiver> findByStudentIdAndSessionIdAndFeeHeadId(Long studentId, Long sessionId, Long feeHeadId);

    boolean existsByStudentIdAndSessionIdAndFeeHeadId(Long studentId, Long sessionId, Long feeHeadId);
}
