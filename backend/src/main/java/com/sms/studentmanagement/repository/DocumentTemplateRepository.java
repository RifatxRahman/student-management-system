package com.sms.studentmanagement.repository;

import com.sms.studentmanagement.entity.DocumentTemplate;
import com.sms.studentmanagement.entity.DocumentType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DocumentTemplateRepository extends JpaRepository<DocumentTemplate, Long> {

    List<DocumentTemplate> findByInstitutionIdOrderByDocTypeAscDefaultTemplateDescIdAsc(Long institutionId);

    List<DocumentTemplate> findByInstitutionIdAndDocTypeOrderByDefaultTemplateDescIdAsc(
            Long institutionId, DocumentType docType);

    Optional<DocumentTemplate> findFirstByInstitutionIdAndDocTypeAndDefaultTemplateTrueOrderByIdAsc(
            Long institutionId, DocumentType docType);

    Optional<DocumentTemplate> findFirstByInstitutionIdAndDocTypeAndActiveTrueOrderByIdAsc(
            Long institutionId, DocumentType docType);
}
