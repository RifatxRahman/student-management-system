package com.sms.studentmanagement.repository;

import com.sms.studentmanagement.entity.Enrollment;
import com.sms.studentmanagement.entity.EnrollmentStatus;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.LocalDate;

public interface EnrollmentRepository extends JpaRepository<Enrollment, Long> {

    @Query("""
            select e from Enrollment e
            join fetch e.session
            join fetch e.schoolClass
            join fetch e.section
            where e.student.id = :studentId
            order by e.startDate desc, e.id desc
            """)
    List<Enrollment> findAllByStudent(@Param("studentId") Long studentId);

    @Query("""
            select e from Enrollment e
            join fetch e.schoolClass
            join fetch e.section
            where e.student.id in :studentIds
              and e.session.id = :sessionId
              and e.status = :status
            """)
    List<Enrollment> findForStudents(
            @Param("studentIds") Collection<Long> studentIds,
            @Param("sessionId") Long sessionId,
            @Param("status") EnrollmentStatus status);

    @Query("select e from Enrollment e where e.student.id = :studentId and e.status = :status")
    List<Enrollment> findByStudentAndStatus(
            @Param("studentId") Long studentId, @Param("status") EnrollmentStatus status);

    @Query("select e from Enrollment e where e.student.id = :studentId and e.session.id = :sessionId and e.status = :status")
    List<Enrollment> findByStudentAndSessionAndStatus(
            @Param("studentId") Long studentId,
            @Param("sessionId") Long sessionId,
            @Param("status") EnrollmentStatus status);

    boolean existsByStudentIdAndStatus(Long studentId, EnrollmentStatus status);

    boolean existsBySchoolClassId(Long schoolClassId);

    boolean existsBySectionId(Long sectionId);

    boolean existsByStudentIdAndSessionIdAndStatus(Long studentId, Long sessionId, EnrollmentStatus status);

    boolean existsBySessionIdAndSectionIdAndRollNumberAndStatus(
            Long sessionId, Long sectionId, int rollNumber, EnrollmentStatus status);

    @Query("""
            select e from Enrollment e
            join fetch e.student
            join fetch e.section sec
            where e.session.id = :sessionId
              and e.section.id = :sectionId
              and e.status = :status
            order by e.rollNumber
            """)
    List<Enrollment> findBySessionIdAndSectionIdAndStatus(
            @Param("sessionId") Long sessionId,
            @Param("sectionId") Long sectionId,
            @Param("status") EnrollmentStatus status);

    @Query("""
            select coalesce(max(e.rollNumber), 0) from Enrollment e
            where e.session.id = :sessionId and e.section.id = :sectionId and e.status = :status
            """)
    int maxRoll(
            @Param("sessionId") Long sessionId,
            @Param("sectionId") Long sectionId,
            @Param("status") EnrollmentStatus status);

    /**
     * এই সেকশনে [fromDate, toDate] সময়ের মধ্যে যাঁরা ছিলেন।
     * শেষ তারিখ "বাদ" ধরা হয়: বদলির দিনে শিক্ষার্থী নতুন সেকশনে গণ্য।
     * একটা দিনের জন্য fromDate ও toDate একই দিন দিন।
     */
    @Query("""
            select e from Enrollment e
            join fetch e.student
            where e.section.id = :sectionId
              and e.startDate <= :toDate
              and (e.endDate is null or e.endDate > :fromDate)
            order by e.rollNumber, e.id
            """)
    List<Enrollment> findInSection(
            @Param("sectionId") Long sectionId,
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate);

    /** এই সেশনে এই ক্লাসের সব সেকশনের শিক্ষার্থীরা (নির্দিষ্ট অবস্থার), সেকশন ও রোল অনুযায়ী। */
    @Query("""
            select e from Enrollment e
            join fetch e.student
            join fetch e.section sec
            where e.session.id = :sessionId
              and e.schoolClass.id = :classId
              and e.status = :status
            order by sec.name, e.rollNumber
            """)
    List<Enrollment> findInClassAndSession(
            @Param("sessionId") Long sessionId,
            @Param("classId") Long classId,
            @Param("status") EnrollmentStatus status);

    /** বরাদ্দ সেকশনগুলোর চলমান শিক্ষার্থীর সংখ্যা (শিক্ষকের ড্যাশবোর্ডের জন্য)। */
    @Query("""
            select count(e) from Enrollment e
            where e.session.id = :sessionId
              and e.section.id in :sectionIds
              and e.status = :status
            """)
    long countActiveInSections(
            @Param("sessionId") Long sessionId,
            @Param("sectionIds") Collection<Long> sectionIds,
            @Param("status") EnrollmentStatus status);

    /** নির্দিষ্ট তারিখের মধ্যে যাদের ভর্তি (শুরু) হয়েছে (ড্যাশবোর্ডের মাসিক ভর্তি চার্টের জন্য)। */
    @Query("select e from Enrollment e where e.startDate between :from and :to")
    List<Enrollment> findStartingBetween(
            @Param("from") LocalDate from,
            @Param("to") LocalDate to);
}