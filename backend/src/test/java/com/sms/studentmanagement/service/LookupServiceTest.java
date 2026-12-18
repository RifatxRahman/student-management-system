package com.sms.studentmanagement.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.sms.studentmanagement.dto.AcademicDtos.ClassResponse;
import com.sms.studentmanagement.dto.AcademicDtos.SectionResponse;
import com.sms.studentmanagement.dto.AcademicDtos.SessionResponse;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

@ExtendWith(MockitoExtension.class)
class LookupServiceTest {

    @Mock
    TeacherService teacherService;

    @Mock
    AcademicSessionService sessionService;

    @Mock
    ClassService classService;

    LookupService service;

    @BeforeEach
    void setUp() {
        service = new LookupService(teacherService, sessionService, classService);
    }

    private static Authentication auth(String role, String subject) {
        Jwt jwt = null;
        if (subject != null) {
            jwt = mock(Jwt.class);
            when(jwt.getSubject()).thenReturn(subject);
        }
        return new UsernamePasswordAuthenticationToken(
                jwt, null, List.of(new SimpleGrantedAuthority("ROLE_" + role)));
    }

    @Test
    void teacherGetsOnlyOwnAssignedLookups() {
        Authentication authentication = auth("TEACHER", "9");
        SessionResponse session = new SessionResponse(1L, "২০২৬", null, null, true);
        ClassResponse clazz = new ClassResponse(15L, "নবম", 12, true);
        SectionResponse section = new SectionResponse(13L, 15L, "ক", null, null, null, null, null, true);
        when(teacherService.mySessions(9L)).thenReturn(List.of(session));
        when(teacherService.myClasses(9L)).thenReturn(List.of(clazz));
        when(teacherService.mySectionsInClass(9L, 15L)).thenReturn(List.of(section));

        assertEquals(List.of(1L), service.sessions(authentication).stream().map(SessionResponse::id).toList());
        assertEquals(List.of(15L), service.classes(authentication).stream().map(ClassResponse::id).toList());
        assertEquals(List.of(13L), service.sections(authentication, 15L).stream().map(SectionResponse::id).toList());
        verifyNoInteractions(sessionService, classService);
    }

    @Test
    void staffAndAccountantGetFullLookups() {
        for (String role : List.of("STAFF", "ACCOUNTANT", "ADMIN")) {
            Authentication authentication = auth(role, null);
            SessionResponse session = new SessionResponse(1L, "২০২৬", null, null, true);
            ClassResponse clazz = new ClassResponse(15L, "নবম", 12, true);
            SectionResponse section = new SectionResponse(13L, 15L, "ক", null, null, null, null, null, true);
            when(sessionService.list()).thenReturn(List.of(session));
            when(classService.listClasses()).thenReturn(List.of(clazz));
            when(classService.listSections(15L)).thenReturn(List.of(section));

            assertEquals(1, service.sessions(authentication).size());
            assertEquals(1, service.classes(authentication).size());
            assertEquals(1, service.sections(authentication, 15L).size());
        }
        verify(sessionService, times(3)).list();
        verify(classService, times(3)).listClasses();
        verify(classService, times(3)).listSections(15L);
        verifyNoInteractions(teacherService);
    }
}
