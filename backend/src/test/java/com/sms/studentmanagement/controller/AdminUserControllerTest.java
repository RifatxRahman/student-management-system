package com.sms.studentmanagement.controller;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sms.studentmanagement.dto.AdminUserDtos.TemporaryPasswordResponse;
import com.sms.studentmanagement.exception.GlobalExceptionHandler;
import com.sms.studentmanagement.security.TemporaryPasswordStore;
import com.sms.studentmanagement.service.AdminUserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/**
 * SEC-10 regression guard: reset-password response-এ আর plaintext password নেই,
 * আর reveal endpoint একবারই password দেয়।
 */
class AdminUserControllerTest {

    private TemporaryPasswordStore store;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        store = new TemporaryPasswordStore();
        AdminUserService adminUserService = mock(AdminUserService.class);

        mvc = MockMvcBuilders.standaloneSetup(
                        new AdminUserController(adminUserService, store))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();

        when(adminUserService.resetPassword(7L)).thenReturn(
                new TemporaryPasswordResponse("user7", store.issue("Temp@12345"),
                        TemporaryPasswordStore.ttlSeconds()));
    }

    @Test
    void resetPasswordReturnsTokenButNoPlaintextPassword() throws Exception {
        mvc.perform(post("/api/admin/users/7/reset-password"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("user7"))
                .andExpect(jsonPath("$.revealToken").isNotEmpty())
                .andExpect(jsonPath("$.expiresInSeconds").value(120))
                .andExpect(jsonPath("$.temporaryPassword").doesNotExist());
    }

    @Test
    void revealEndpointReturnsPasswordOnlyOnce() throws Exception {
        String body = mvc.perform(post("/api/admin/users/7/reset-password"))
                .andReturn().getResponse().getContentAsString();
        String token = body.split("\"revealToken\":\"")[1].split("\"")[0];

        mvc.perform(post("/api/admin/users/temp-password/{token}", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.temporaryPassword").value("Temp@12345"));

        mvc.perform(post("/api/admin/users/temp-password/{token}", token))
                .andExpect(status().isNotFound());
    }
}
