package com.sms.studentmanagement.repository;

import com.sms.studentmanagement.entity.EnrollmentStatus;
import com.sms.studentmanagement.entity.Gender;
import com.sms.studentmanagement.entity.Student;
import com.sms.studentmanagement.entity.StudentStatus;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StudentRepository extends JpaRepository<Student, Long> {

    // DB-02: নাম ও ফোনে মাঝের অংশও খোঁজা হয় (LIKE '%q%'), তাই ওখানে index ব্যবহার হয় না।
    // studentCode শুরু থেকে লেখা হয়, তাই prefix match — uk_students_code index কাজে লাগে।
    @Query("""
            select s from Student s
            where (:status is null or s.status = :status)
              and (:gender is null or s.gender = :gender)
              and (:q is null
                   or lower(s.fullName) like lower(concat('%', :q, '%'))
                   or s.studentCode like concat(:q, '%')
                   or s.phone like concat('%', :q, '%')
                   or s.fatherPhone like concat('%', :q, '%'))
              and (:enrolledFilter = false or exists (
                    select 1 from Enrollment e
                    where e.student = s
                      and e.session.id = :sessionId
                      and e.status = :activeStatus
                      and (:classId is null or e.schoolClass.id = :classId)
                      and (:sectionId is null or e.section.id = :sectionId)))
            """)
    Page<Student> search(
            @Param("status") StudentStatus status,
            @Param("gender") Gender gender,
            @Param("q") String q,
            @Param("enrolledFilter") boolean enrolledFilter,
            @Param("sessionId") Long sessionId,
            @Param("classId") Long classId,
            @Param("sectionId") Long sectionId,
            @Param("activeStatus") EnrollmentStatus activeStatus,
            Pageable pageable);

    // নেটিভ কুয়েরি @SQLRestriction মানে না, তাই মোছা শিক্ষার্থী এখান থেকেই পাওয়া যায়
    /**
     * DB-03: **শুধু admin-এর মোছা শিক্ষার্থীর তালিকা** (PERF-02: পাতা ভাগে)।
     * নেটিভ কুয়েরি `@SQLRestriction` মানে না — তাই soft-deleted সারিও ফেরে।
     * সাধারণ (non-deleted) flow-এ এই method ব্যবহার করা যাবে না।
     */
    @Query(value = "select * from students where deleted_at is not null order by deleted_at desc, id desc",
            countQuery = "select count(*) from students where deleted_at is not null",
            nativeQuery = true)
    Page<Student> findDeletedPageForAdmin(Pageable pageable);

    /** DB-03: **শুধু admin-এর restore flow** — মোছা (soft-deleted) শিক্ষার্থী আইডি দিয়ে আনে। */
    @Query(value = "select * from students where id = :id and deleted_at is not null",
            nativeQuery = true)
    Optional<Student> findDeletedByIdForAdmin(@Param("id") Long id);
}