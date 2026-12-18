package com.seongbe.ticketing.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.seongbe.ticketing.member.repository.MemberRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"local", "test"})
class AuthControllerTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    MemberRepository memberRepository;

    @BeforeEach
    void setUp() throws Exception {
        mockMvc.perform(post("/api/members").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"loginId":"user_01","password":"password123","name":"홍길동",
                                 "phone":"010-1234-5678","gender":"FEMALE"}
                                """))
                .andExpect(status().isCreated());
    }

    @AfterEach
    void tearDown() {
        memberRepository.deleteAllInBatch();
    }

    @Test
    void login_올바른계정_200과내정보() throws Exception {
        login(new MockHttpSession(), "password123")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.loginId").value("user_01"));
    }

    @Test
    void login_성공시_세션ID변경() throws Exception {
        MockHttpSession session = new MockHttpSession();
        String before = session.getId();

        login(session, "password123").andExpect(status().isOk());

        assertThat(session.getId()).isNotEqualTo(before);
    }

    @Test
    void login_비밀번호틀림_401() throws Exception {
        login(new MockHttpSession(), "wrong-password")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
    }

    @Test
    void login_없는아이디_401() throws Exception {
        mockMvc.perform(post("/api/auth/login").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"loginId\":\"nobody\",\"password\":\"password123\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
    }

    @Test
    void me_로그인후_200() throws Exception {
        MockHttpSession session = loggedInSession();

        mockMvc.perform(get("/api/members/me").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.loginId").value("user_01"))
                .andExpect(jsonPath("$.gender").value("FEMALE"));
    }

    @Test
    void logout_로그인상태_204후세션무효화() throws Exception {
        MockHttpSession session = loggedInSession();

        mockMvc.perform(post("/api/auth/logout").with(csrf()).session(session))
                .andExpect(status().isNoContent());

        assertThat(session.isInvalid()).isTrue();
        mockMvc.perform(get("/api/members/me").session(session))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void 없는URL_로그인상태_404() throws Exception {
        mockMvc.perform(get("/api/no-such-path").session(loggedInSession()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void 지원하지않는메서드_로그인상태_405() throws Exception {
        mockMvc.perform(put("/api/members/me").with(csrf()).session(loggedInSession()))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.code").value("METHOD_NOT_ALLOWED"));
    }

    private MockHttpSession loggedInSession() throws Exception {
        MockHttpSession session = new MockHttpSession();
        login(session, "password123").andExpect(status().isOk());
        return session;
    }

    private ResultActions login(MockHttpSession session, String password) throws Exception {
        return mockMvc.perform(post("/api/auth/login").with(csrf()).session(session)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"loginId\":\"user_01\",\"password\":\"%s\"}".formatted(password)));
    }
}
