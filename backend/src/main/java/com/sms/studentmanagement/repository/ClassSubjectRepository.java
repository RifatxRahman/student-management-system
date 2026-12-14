package com.sms.studentmanagement.repository;

import com.sms.studentmanagement.entity.ClassSubject;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ClassSubjectRepository extends JpaRepository<ClassSubject, Long> {

    @Query("select cs from ClassSubject cs join fetch cs.subject s "
            + "left join fetch cs.combinedPairSubject "
            + "where cs.schoolClass.id = :classId order by cs.subjectOrder asc, s.name asc")
    List<ClassSubject> findAllWithSubject(@Param("classId") Long classId);

    Optional<ClassSubject> findBySchoolClassIdAndSubjectId(Long classId, Long subjectId);

    boolean existsBySubjectId(Long subjectId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from ClassSubject cs where cs.schoolClass.id = :classId and cs.subject.id = :subjectId")
    int deleteAssignment(@Param("classId") Long classId, @Param("subjectId") Long subjectId);
    boolean existsBySchoolClassIdAndSubjectId(Long classId, Long subjectId);
}