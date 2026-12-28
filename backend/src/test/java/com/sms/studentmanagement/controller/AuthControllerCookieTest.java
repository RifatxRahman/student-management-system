package com.sms.studentmanagement.controller;

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sms.studentmanagement.config.AppProperties;
import com.sms.studentmanagement.entity.Role;
import com.sms.studentmanagement.entity.User;
import com.sms.studentmanagement.entity.UserStatus;
import com.sms.studentmanagement.service.AuthService;
import com.sms.studentmanagement.service.PasswordResetService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/**
 * SEC-03 regression guard: login response-এর refresh cookie-তে Secure flag
 * ঠিকভাবে বসে কি না, সেটা আসল AuthController দিয়ে প্রমাণ করে।
 */
class AuthControllerCookieTest {

    private MockMvc mvcWith(boolean cookieSecure) {
        AppProperties.Security security =
                new AppProperties.Security("test-secret", 15, 7, cookieSecure, 5, 15);

        return MockMvcBuilders.standaloneSetup(
                        new AuthController(mockAuthService(), mock(PasswordResetService.class),
                                new AppProperties(security, null)))
                .build();
    }

    private AuthService mockAuthService() {
        User user = mock(User.class);
        when(user.getId()).thenReturn(1L);
        when(user.getUsername()).thenReturn("admin");
        when(user.getFullName()).thenReturn("Admin");
        when(user.getRole()).thenReturn(Role.ADMIN);
        when(user.getStatus()).thenReturn(UserStatus.ACTIVE);
        when(user.isMustChangePassword()).thenReturn(false);

        AuthService authService = mock(AuthService.class);
        when(authService.login("admin", "secret"))
                .thenReturn(new AuthService.Tokens("access-token", "refresh-token", user));

        return authService;
    }

    @Test
    void loginSetsSecureRefreshCookieWhenCookieSecureIsOn() throws Exception {
        mvcWith(true)
                .perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"password\":\"secret\"}"))
                .andExpect(status().isOk())
                .andExpect(header().string(
                                HttpHeaders.SET_COOKIE,
                                allOf(
                                        containsString("refresh_token=refresh-token"),
                                        containsString("Secure"),
                                        containsString("HttpOnly"),
                                        containsString("SameSite=Strict"),
                                        containsString("Path=/api/auth"))));
    }

    @Test
    void loginOmitsSecureFlagWhenCookieSecureIsOff() throws Exception {
        mvcWith(false)
                .perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"password\":\"secret\"}"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.SET_COOKIE, not(containsString("Secure"))));
    }
}
