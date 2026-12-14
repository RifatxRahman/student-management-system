package com.sms.studentmanagement.repository;

import com.sms.studentmanagement.entity.Section;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SectionRepository extends JpaRepository<Section, Long> {

    List<Section> findBySchoolClassIdOrderByName(Long classId);

    Optional<Section> findBySchoolClassIdAndNameIgnoreCase(Long classId, String name);

    @Query("""
            select s from Section s
            join fetch s.schoolClass c
            left join fetch s.institution
            left join fetch s.classTeacher
            where (:classId is null or c.id = :classId)
            order by c.displayOrder asc, s.name asc
            """)
    List<Section> searchOrdered(@Param("classId") Long classId);
}