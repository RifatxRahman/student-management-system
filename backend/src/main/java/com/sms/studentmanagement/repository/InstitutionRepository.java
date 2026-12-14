package com.sms.studentmanagement.repository;

import com.sms.studentmanagement.entity.Institution;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InstitutionRepository extends JpaRepository<Institution, Long> {

    List<Institution> findAllByOrderByDefaultInstitutionDescIdAsc();

    Optional<Institution> findFirstByDefaultInstitutionTrueAndActiveTrueOrderByIdAsc();

    Optional<Institution> findFirstByActiveTrueOrderByIdAsc();

    boolean existsByCodeIgnoreCase(String code);

    boolean existsByCodeIgnoreCaseAndIdNot(String code, Long id);
}
