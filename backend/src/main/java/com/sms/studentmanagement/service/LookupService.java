package com.sms.studentmanagement.service;

import com.sms.studentmanagement.dto.AcademicDtos.ClassResponse;
import com.sms.studentmanagement.dto.AcademicDtos.SectionResponse;
import com.sms.studentmanagement.dto.AcademicDtos.SessionResponse;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * ড্রপডাউনের জন্য সেশন/ক্লাস/সেকশনের তালিকা।
 * শিক্ষক শুধু নিজের বরাদ্দ দেখেন; Admin, STAFF ও ACCOUNTANT পুরো তালিকা দেখেন।
 */
@Service
@RequiredArgsConstructor
public class LookupService {

    private final TeacherService teacherService;
    private final AcademicSessionService sessionService;
    private final ClassService classService;

    @Transactional(readOnly = true)
    public List<SessionResponse> sessions(Authentication authentication) {
        if (isTeacher(authentication)) {
            return teacherService.mySessions(userId(authentication));
        }
        return sessionService.list();
    }

    @Transactional(readOnly = true)
    public List<ClassResponse> classes(Authentication authentication) {
        if (isTeacher(authentication)) {
            return teacherService.myClasses(userId(authentication));
        }
        return classService.listClasses();
    }

    @Transactional(readOnly = true)
    public List<SectionResponse> sections(Authentication authentication, Long classId) {
        if (isTeacher(authentication)) {
            return teacherService.mySectionsInClass(userId(authentication), classId);
        }
        return classService.listSections(classId);
    }

    private static boolean isTeacher(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .anyMatch(a -> "ROLE_TEACHER".equals(a.getAuthority()));
    }

    private static Long userId(Authentication authentication) {
        Jwt jwt = (Jwt) authentication.getPrincipal();
        return Long.valueOf(jwt.getSubject());
    }
}
