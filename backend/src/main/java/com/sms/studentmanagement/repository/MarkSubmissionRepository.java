package com.sms.studentmanagement.repository;

import com.sms.studentmanagement.entity.MarkSubmission;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MarkSubmissionRepository extends JpaRepository<MarkSubmission, Long> {

    Optional<MarkSubmission> findByExamSubjectIdAndSectionId(Long examSubjectId, Long sectionId);
}
