package com.sms.studentmanagement.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sms.studentmanagement.security.Actor;
import com.sms.studentmanagement.service.MarksService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/** submit/reopen 204 দেয়, নইলে frontend খালি body-কে JSON ভেবে ভুল দেখায়। */
class MarksControllerTest {

    private MarksService service;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        service = mock(MarksService.class);
        mvc = MockMvcBuilders.standaloneSetup(new MarksController(service)).build();
    }

    private JwtAuthenticationToken auth() {
        Jwt jwt = Jwt.withTokenValue("token")
                .header("alg", "none")
                .subject("8")
                .claim("role", "TEACHER")
                .build();
        return new JwtAuthenticationToken(jwt);
    }

    private static final String BODY = "{\"examId\":34,\"sectionId\":13,\"subjectId\":1}";

    @Test
    void submitReturnsNoContent() throws Exception {
        mvc.perform(post("/api/marks/submit")
                        .principal(auth())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY))
                .andExpect(status().isNoContent());
        verify(service).submit(any(Actor.class), any());
    }

    @Test
    void reopenReturnsNoContent() throws Exception {
        mvc.perform(post("/api/marks/reopen")
                        .principal(auth())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY))
                .andExpect(status().isNoContent());
        verify(service).reopen(any(Actor.class), any());
    }
}
