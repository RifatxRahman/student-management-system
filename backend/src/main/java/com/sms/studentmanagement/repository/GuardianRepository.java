package com.sms.studentmanagement.repository;

import com.sms.studentmanagement.entity.EnrollmentStatus;
import com.sms.studentmanagement.entity.Guardian;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface GuardianRepository extends JpaRepository<Guardian, Long> {

    Optional<Guardian> findByPhone(String phone);

    Optional<Guardian> findFirstByPhoneOrderByIdAsc(String phone);

    Optional<Guardian> findByUserId(Long userId);

    // DB-02: নাম ও ফোনে মাঝের অংশও খোঁজা হয় (LIKE '%q%'), তাই ওখানে index ব্যবহার হয় না।
    // studentCode শুরু থেকে লেখা হয়, তাই prefix match — uk_students_code index কাজে লাগে।
    @Query("""
            select distinct g from Guardian g
            where (:q is null
                   or lower(g.fullName) like lower(concat('%', :q, '%'))
                   or g.phone like concat('%', :q, '%')
                   or (g.altPhone is not null and g.altPhone like concat('%', :q, '%'))
                   or (g.nid is not null and g.nid like concat('%', :q, '%'))
                   or exists (
                        select 1 from StudentGuardian sg
                        join sg.student s
                        where sg.guardian = g
                          and (lower(s.fullName) like lower(concat('%', :q, '%'))
                               or s.studentCode like concat(:q, '%')
                               or exists (
                                    select 1 from Enrollment e
                                    where e.student = s
                                      and e.status = :activeStatus
                                      and str(e.rollNumber) = :q))))
              and (:enrolledFilter = false or exists (
                    select 1 from StudentGuardian sg2
                    join sg2.student s2
                    join Enrollment e2 on e2.student = s2
                    where sg2.guardian = g
                      and e2.status = :activeStatus
                      and (:sessionId is null or e2.session.id = :sessionId)
                      and (:classId is null or e2.schoolClass.id = :classId)
                      and (:sectionId is null or e2.section.id = :sectionId)))
            order by g.fullName
            """)
    List<Guardian> searchAdvanced(
            @Param("q") String q,
            @Param("enrolledFilter") boolean enrolledFilter,
            @Param("sessionId") Long sessionId,
            @Param("classId") Long classId,
            @Param("sectionId") Long sectionId,
            @Param("activeStatus") EnrollmentStatus activeStatus,
            Pageable pageable);
}
