package com.sms.studentmanagement.repository;

import com.sms.studentmanagement.entity.ExamSeatPlan;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ExamSeatPlanRepository extends JpaRepository<ExamSeatPlan, Long> {

    @Query("""
            select sp from ExamSeatPlan sp
            left join fetch sp.room
            where sp.exam.id = :examId
            order by sp.roomName asc, sp.benchNumber asc, sp.id asc
            """)
    List<ExamSeatPlan> findAllByExamId(@Param("examId") Long examId);

    List<ExamSeatPlan> findByExamIdAndEnrollmentIdIn(Long examId, List<Long> enrollmentIds);

    void deleteByExamId(Long examId);

    void deleteByExamIdAndEnrollmentIdIn(Long examId, List<Long> enrollmentIds);
}
