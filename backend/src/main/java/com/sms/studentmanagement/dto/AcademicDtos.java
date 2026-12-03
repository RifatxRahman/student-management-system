package com.sms.studentmanagement.dto;

import com.sms.studentmanagement.entity.AcademicSession;
import com.sms.studentmanagement.entity.SchoolClass;
import com.sms.studentmanagement.entity.Section;
import com.sms.studentmanagement.entity.Subject;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public final class AcademicDtos {

    private AcademicDtos() {
    }

    // ---------- Academic Session ----------
    public record SessionRequest(
            @NotBlank @Size(max = 50) String name,
            @NotNull LocalDate startDate,
            @NotNull LocalDate endDate) {
    }

    public record SessionResponse(
            Long id, String name, LocalDate startDate, LocalDate endDate, boolean active, boolean locked) {

        public SessionResponse(Long id, String name, LocalDate startDate, LocalDate endDate, boolean active) {
            this(id, name, startDate, endDate, active, false);
        }

        public static SessionResponse from(AcademicSession s) {
            return new SessionResponse(
                    s.getId(), s.getName(), s.getStartDate(), s.getEndDate(), s.isActive(), s.isLocked());
        }
    }

    // ---------- Class ----------
    public record ClassRequest(
            @NotBlank @Size(max = 50) String name,
            @Size(max = 80) String nameEn,
            @Min(0) @Max(1000) int displayOrder,
            boolean hasGroup) {

        public ClassRequest(String name, int displayOrder) {
            this(name, null, displayOrder, false);
        }
    }

    public record ClassResponse(
            Long id, String name, String nameEn, int displayOrder, boolean hasGroup, boolean active) {

        public ClassResponse(Long id, String name, int displayOrder, boolean active) {
            this(id, name, null, displayOrder, false, active);
        }

        public static ClassResponse from(SchoolClass c) {
            return new ClassResponse(
                    c.getId(), c.getName(), c.getNameEn(), c.getDisplayOrder(), c.isHasGroup(), c.isActive());
        }
    }

    // ---------- Section ----------
    public record SectionRequest(
            @NotBlank @Size(max = 20) String name,
            @Size(max = 40) String shift,
            @Size(max = 40) String medium,
            @Size(max = 50) String groupName,
            Long institutionId,
            @Min(1) @Max(1000) Integer capacity,
            Long classTeacherId) {

        public SectionRequest(String name) {
            this(name, null, null, null, null, null, null);
        }

        public SectionRequest(
                String name, String shift, String medium, String groupName, Long institutionId) {
            this(name, shift, medium, groupName, institutionId, null, null);
        }
    }

    public record SectionResponse(
            Long id,
            Long classId,
            String className,
            Integer classOrder,
            String name,
            String shift,
            String medium,
            String groupName,
            Long institutionId,
            String institutionName,
            Integer capacity,
            Long classTeacherId,
            String classTeacherName,
            boolean active) {

        public SectionResponse(
                Long id,
                Long classId,
                String name,
                String shift,
                String medium,
                String groupName,
                Long institutionId,
                String institutionName,
                boolean active) {
            this(id, classId, null, null, name, shift, medium, groupName,
                    institutionId, institutionName, null, null, null, active);
        }

        public static SectionResponse from(Section s) {
            return new SectionResponse(
                    s.getId(),
                    s.getSchoolClass().getId(),
                    s.getSchoolClass().getName(),
                    s.getSchoolClass().getDisplayOrder(),
                    s.getName(),
                    s.getShift(),
                    s.getMedium(),
                    s.getGroupName(),
                    s.getInstitution() != null ? s.getInstitution().getId() : null,
                    s.getInstitution() != null ? s.getInstitution().getName() : null,
                    s.getCapacity(),
                    s.getClassTeacher() != null ? s.getClassTeacher().getId() : null,
                    s.getClassTeacher() != null ? s.getClassTeacher().getFullName() : null,
                    s.isActive());
        }
    }

    // ---------- Subject ----------
    public record SubjectRequest(
            @NotBlank @Size(max = 100) String name,
            @NotBlank
            @Size(max = 20)
            @Pattern(regexp = "^[A-Za-z0-9_-]+$",
                    message = "কোডে শুধু ইংরেজি অক্ষর, সংখ্যা, আন্ডারস্কোর ও হাইফেন চলবে")
            String code) {
    }

    public record SubjectResponse(Long id, String name, String code, boolean active) {

        public static SubjectResponse from(Subject s) {
            return new SubjectResponse(s.getId(), s.getName(), s.getCode(), s.isActive());
        }
    }

    // ---------- Class-Subject ----------
    public record AssignSubjectRequest(@NotNull Long subjectId) {
    }
}