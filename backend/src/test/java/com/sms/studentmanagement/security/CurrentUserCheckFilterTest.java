package com.sms.studentmanagement.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.sms.studentmanagement.entity.Role;
import com.sms.studentmanagement.entity.User;
import com.sms.studentmanagement.entity.UserStatus;
import com.sms.studentmanagement.repository.UserRepository;
import jakarta.servlet.FilterChain;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

/**
 * SEC-11: token-এর "ver" claim আর DB-র token_version না মিললে অনুরোধ ৪০১ হবে।
 */
class CurrentUserCheckFilterTest {

    UserRepository userRepository;
    CurrentUserCheckFilter filter;
    MockHttpServletRequest request;
    MockHttpServletResponse response;
    FilterChain chain;
    User user;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        filter = new CurrentUserCheckFilter(userRepository);
        request = new MockHttpServletRequest("GET", "/api/students");
        response = new MockHttpServletResponse();
        chain = mock(FilterChain.class);

        user = new User();
        user.setId(7L);
        user.setUsername("teacher1");
        user.setRole(Role.TEACHER);
        user.setStatus(UserStatus.ACTIVE);
        user.setTokenVersion(3L);
        when(userRepository.findById(7L)).thenReturn(Optional.of(user));
    }

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void currentVersionPassesTheRequest() throws Exception {
        authenticate(3L);

        filter.doFilter(request, response, chain);

        assertEquals(200, response.getStatus());
        assertTrue(response.getContentAsString().isEmpty());
    }

    @Test
    void oldVersionIsRejectedWithUnauthorized() throws Exception {
        authenticate(2L);

        filter.doFilter(request, response, chain);

        assertEquals(401, response.getStatus());
        assertTrue(response.getContentAsString().contains("আবার লগইন করুন"));
    }

    @Test
    void missingVersionClaimIsRejected() throws Exception {
        Jwt jwt = Jwt.withTokenValue("token")
                .header("alg", "HS256")
                .claim("sub", "7")
                .claim("role", "TEACHER")
                .build();
        SecurityContextHolder.getContext().setAuthentication(
                new JwtAuthenticationToken(jwt, List.of(new SimpleGrantedAuthority("ROLE_TEACHER"))));

        filter.doFilter(request, response, chain);

        assertEquals(401, response.getStatus());
        assertFalse(response.getContentAsString().isEmpty());
    }

    private void authenticate(long version) {
        Jwt jwt = Jwt.withTokenValue("token")
                .header("alg", "HS256")
                .claim("sub", "7")
                .claim("role", "TEACHER")
                .claim("ver", version)
                .build();
        SecurityContextHolder.getContext().setAuthentication(
                new JwtAuthenticationToken(jwt, List.of(new SimpleGrantedAuthority("ROLE_TEACHER"))));
    }
}
