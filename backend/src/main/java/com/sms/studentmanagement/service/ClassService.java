package com.sms.studentmanagement.service;

import com.sms.studentmanagement.dto.AcademicDtos.AssignSubjectRequest;
import com.sms.studentmanagement.dto.AcademicDtos.ClassResponse;
import com.sms.studentmanagement.dto.AcademicDtos.ClassSubjectResponse;
import com.sms.studentmanagement.dto.AcademicDtos.SectionResponse;
import com.sms.studentmanagement.dto.AcademicDtos.SubjectResponse;
import com.sms.studentmanagement.entity.ClassSubject;
import com.sms.studentmanagement.entity.Institution;
import com.sms.studentmanagement.entity.SchoolClass;
import com.sms.studentmanagement.entity.Section;
import com.sms.studentmanagement.entity.Subject;
import com.sms.studentmanagement.entity.Teacher;
import com.sms.studentmanagement.exception.ApiException;
import com.sms.studentmanagement.exception.NotFoundException;
import com.sms.studentmanagement.repository.ClassSubjectRepository;
import com.sms.studentmanagement.repository.EnrollmentRepository;
import com.sms.studentmanagement.repository.InstitutionRepository;
import com.sms.studentmanagement.repository.SchoolClassRepository;
import com.sms.studentmanagement.repository.SectionRepository;
import com.sms.studentmanagement.repository.SubjectRepository;
import com.sms.studentmanagement.repository.TeacherRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ClassService {

    private final SchoolClassRepository classRepository;
    private final SectionRepository sectionRepository;
    private final SubjectRepository subjectRepository;
    private final ClassSubjectRepository classSubjectRepository;
    private final InstitutionRepository institutionRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final TeacherRepository teacherRepository;

    // ---------- Class ----------
    @Transactional(readOnly = true)
    public List<ClassResponse> listClasses() {
        return classRepository.findAll(Sort.by("displayOrder", "name")).stream()
                .map(ClassResponse::from)
                .toList();
    }

    @Transactional
    public ClassResponse createClass(String name, int displayOrder) {
        return createClass(name, null, displayOrder, false);
    }

    @Transactional
    public ClassResponse createClass(String name, String nameEn, int displayOrder, boolean hasGroup) {
        SchoolClass schoolClass = new SchoolClass();
        schoolClass.setName(name.trim());
        schoolClass.setNameEn(trimOrNull(nameEn));
        schoolClass.setDisplayOrder(displayOrder);
        schoolClass.setHasGroup(hasGroup);
        schoolClass.setActive(true);
        return ClassResponse.from(classRepository.saveAndFlush(schoolClass));
    }

    @Transactional
    public ClassResponse updateClass(Long id, String name, int displayOrder) {
        return updateClass(id, name, null, displayOrder, false);
    }

    @Transactional
    public ClassResponse updateClass(Long id, String name, String nameEn, int displayOrder, boolean hasGroup) {
        SchoolClass schoolClass = findClass(id);
        schoolClass.setName(name.trim());
        schoolClass.setNameEn(trimOrNull(nameEn));
        schoolClass.setDisplayOrder(displayOrder);
        schoolClass.setHasGroup(hasGroup);
        classRepository.flush();
        return ClassResponse.from(schoolClass);
    }

    @Transactional
    public void deleteClass(Long id) {
        SchoolClass schoolClass = findClass(id);
        if (enrollmentRepository.existsBySchoolClassId(id)) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "এই শ্রেণিতে শিক্ষার্থী ভর্তি আছে, তাই মুছে ফেলা যাবে না; শুধু নিষ্ক্রিয় (Inactive) করা যাবে।");
        }
        if (!sectionRepository.findBySchoolClassIdOrderByName(id).isEmpty()) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "এই শ্রেণিতে শাখা রয়েছে; আগে শাখাগুলো মুছুন অথবা শ্রেণিটি নিষ্ক্রিয় করুন।");
        }
        classRepository.delete(schoolClass);
    }

    @Transactional
    public ClassResponse setClassActive(Long id, boolean active) {
        SchoolClass schoolClass = findClass(id);
        schoolClass.setActive(active);
        classRepository.flush();
        return ClassResponse.from(schoolClass);
    }

    // ---------- Section ----------
    @Transactional(readOnly = true)
    public List<SectionResponse> listAllSections(Long classId) {
        return sectionRepository.searchOrdered(classId).stream()
                .map(SectionResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<SectionResponse> listSections(Long classId) {
        findClass(classId);
        return sectionRepository.searchOrdered(classId).stream()
                .map(SectionResponse::from)
                .toList();
    }

    @Transactional
    public SectionResponse createSection(Long classId, String name) {
        return createSection(classId, name, null, null, null, null, null, null);
    }

    @Transactional
    public SectionResponse createSection(
            Long classId, String name, String shift, String medium, String groupName, Long institutionId) {
        return createSection(classId, name, shift, medium, groupName, institutionId, null, null);
    }

    @Transactional
    public SectionResponse createSection(
            Long classId,
            String name,
            String shift,
            String medium,
            String groupName,
            Long institutionId,
            Integer capacity,
            Long classTeacherId) {
        SchoolClass schoolClass = findClass(classId);
        if (!schoolClass.isActive()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "নিষ্ক্রিয় Class-এ Section যোগ করা যাবে না");
        }
        Section section = new Section();
        section.setSchoolClass(schoolClass);
        section.setName(name.trim());
        section.setShift(trimOrNull(shift));
        section.setMedium(trimOrNull(medium));
        section.setGroupName(trimOrNull(groupName));
        section.setInstitution(resolveInstitutionOrDefault(institutionId));
        section.setCapacity(capacity);
        section.setClassTeacher(resolveTeacher(classTeacherId));
        section.setActive(true);
        return SectionResponse.from(sectionRepository.saveAndFlush(section));
    }

    @Transactional
    public SectionResponse updateSection(Long sectionId, String name) {
        return updateSection(sectionId, name, null, null, null, null, null, null);
    }

    @Transactional
    public SectionResponse updateSection(
            Long sectionId, String name, String shift, String medium, String groupName, Long institutionId) {
        return updateSection(sectionId, name, shift, medium, groupName, institutionId, null, null);
    }

    @Transactional
    public SectionResponse updateSection(
            Long sectionId,
            String name,
            String shift,
            String medium,
            String groupName,
            Long institutionId,
            Integer capacity,
            Long classTeacherId) {
        Section section = findSection(sectionId);
        section.setName(name.trim());
        section.setShift(trimOrNull(shift));
        section.setMedium(trimOrNull(medium));
        section.setGroupName(trimOrNull(groupName));
        section.setInstitution(resolveInstitutionOrDefault(institutionId));
        section.setCapacity(capacity);
        section.setClassTeacher(resolveTeacher(classTeacherId));
        sectionRepository.flush();
        return SectionResponse.from(section);
    }

    @Transactional
    public void deleteSection(Long sectionId) {
        Section section = findSection(sectionId);
        if (enrollmentRepository.existsBySectionId(sectionId)) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "এই শাখায় শিক্ষার্থী ভর্তি আছে, তাই মুছে ফেলা যাবে না; শুধু নিষ্ক্রিয় (Inactive) করা যাবে।");
        }
        sectionRepository.delete(section);
    }

    private Teacher resolveTeacher(Long teacherId) {
        if (teacherId == null) {
            return null;
        }
        return teacherRepository.findById(teacherId)
                .orElseThrow(() -> new NotFoundException("শিক্ষক পাওয়া যায়নি"));
    }

    private Institution resolveInstitution(Long institutionId) {
        if (institutionId == null) {
            return null;
        }
        return institutionRepository.findById(institutionId)
                .orElseThrow(() -> new NotFoundException("প্রতিষ্ঠান/ব্রাঞ্চ পাওয়া যায়নি"));
    }

    /** শাখা না বাছলে ডিফল্ট (না থাকলে প্রথম সক্রিয়) প্রতিষ্ঠানে যুক্ত হয়, যাতে শাখাভিত্তিক হিসাব সবসময় কাজ করে। */
    private Institution resolveInstitutionOrDefault(Long institutionId) {
        if (institutionId != null) {
            return resolveInstitution(institutionId);
        }
        return institutionRepository.findFirstByDefaultInstitutionTrueAndActiveTrueOrderByIdAsc()
                .or(() -> institutionRepository.findFirstByActiveTrueOrderByIdAsc())
                .orElse(null);
    }

    private static String trimOrNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    @Transactional
    public SectionResponse setSectionActive(Long sectionId, boolean active) {
        Section section = findSection(sectionId);
        section.setActive(active);
        sectionRepository.flush();
        return SectionResponse.from(section);
    }

    // ---------- Class-Subject ----------
    @Transactional(readOnly = true)
    public List<ClassSubjectResponse> listClassSubjects(Long classId) {
        findClass(classId);
        return classSubjectRepository.findAllWithSubject(classId).stream()
                .map(ClassSubjectResponse::from)
                .toList();
    }

    @Transactional
    public ClassSubjectResponse assignSubject(Long classId, Long subjectId) {
        return assignSubject(classId, new AssignSubjectRequest(subjectId));
    }

    @Transactional
    public ClassSubjectResponse assignSubject(Long classId, AssignSubjectRequest req) {
        SchoolClass schoolClass = findClass(classId);
        Subject subject = subjectRepository.findById(req.subjectId())
                .orElseThrow(() -> new NotFoundException("Subject পাওয়া যায়নি"));
        if (!schoolClass.isActive() || !subject.isActive()) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "নিষ্ক্রিয় Class বা Subject-এর সাথে যুক্ত করা যাবে না");
        }
        ClassSubject assignment = new ClassSubject();
        assignment.setSchoolClass(schoolClass);
        assignment.setSubject(subject);
        applyCurriculumConfig(assignment, req, subject.getId());
        classSubjectRepository.saveAndFlush(assignment);
        return ClassSubjectResponse.from(assignment);
    }

    @Transactional
    public ClassSubjectResponse updateClassSubject(Long classId, Long subjectId, AssignSubjectRequest req) {
        findClass(classId);
        ClassSubject assignment = classSubjectRepository.findBySchoolClassIdAndSubjectId(classId, subjectId)
                .orElseThrow(() -> new NotFoundException("এই Class-এ এই Subject যুক্ত নেই"));
        applyCurriculumConfig(assignment, req, subjectId);
        classSubjectRepository.flush();
        return ClassSubjectResponse.from(assignment);
    }

    private void applyCurriculumConfig(ClassSubject cs, AssignSubjectRequest req, Long subjectId) {
        cs.setSubjectOrder(req.subjectOrder() != null ? req.subjectOrder() : 0);
        cs.setSubjectGroup(req.subjectGroup() != null && !req.subjectGroup().isBlank()
                ? req.subjectGroup().trim().toUpperCase() : "COMMON");
        cs.setSubjectType(req.subjectType() != null && !req.subjectType().isBlank()
                ? req.subjectType().trim().toUpperCase() : "COMPULSORY");
        cs.setFullMarks(req.fullMarks() != null ? req.fullMarks() : new java.math.BigDecimal("100.00"));
        cs.setPassMarks(req.passMarks() != null ? req.passMarks() : new java.math.BigDecimal("33.00"));
        cs.setCqFull(req.cqFull());
        cs.setCqPass(req.cqPass());
        cs.setMcqFull(req.mcqFull());
        cs.setMcqPass(req.mcqPass());
        cs.setPracticalFull(req.practicalFull());
        cs.setPracticalPass(req.practicalPass());
        if (req.combinedPairSubjectId() != null) {
            if (req.combinedPairSubjectId().equals(subjectId)) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "একই বিষয় নিজের সাথে পেয়ার করা যাবে না");
            }
            Subject pair = subjectRepository.findById(req.combinedPairSubjectId())
                    .orElseThrow(() -> new NotFoundException("পেয়ার Subject পাওয়া যায়নি"));
            cs.setCombinedPairSubject(pair);
        } else {
            cs.setCombinedPairSubject(null);
        }
    }

    @Transactional
    public void removeSubject(Long classId, Long subjectId) {
        int deleted = classSubjectRepository.deleteAssignment(classId, subjectId);
        if (deleted == 0) {
            throw new NotFoundException("এই Class-এ এই Subject যুক্ত নেই");
        }
    }

    private SchoolClass findClass(Long id) {
        return classRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Class পাওয়া যায়নি"));
    }

    private Section findSection(Long id) {
        return sectionRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Section পাওয়া যায়নি"));
    }
}