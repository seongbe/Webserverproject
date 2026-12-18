package com.seongbe.ticketing.member.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.seongbe.ticketing.member.domain.Member;
import com.seongbe.ticketing.member.repository.MemberRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"local", "test"})
class MemberControllerTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    MemberRepository memberRepository;

    @AfterEach
    void tearDown() {
        memberRepository.deleteAllInBatch();
    }

    @Test
    void signUp_정상요청_201과회원정보반환() throws Exception {
        signUp("user_01")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.loginId").value("user_01"))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
    }

    @Test
    void signUp_비밀번호는BCrypt로저장() throws Exception {
        signUp("user_01").andExpect(status().isCreated());

        Member saved = memberRepository.findByLoginId("user_01").orElseThrow();
        assertThat(saved.getPasswordHash()).isNotEqualTo("password123").startsWith("$2a$10$");
    }

    @Test
    void signUp_같은아이디_409() throws Exception {
        signUp("user_01").andExpect(status().isCreated());

        signUp("user_01")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_LOGIN_ID"));
    }

    @Test
    void signUp_아이디형식오류_400() throws Exception {
        signUp("Bad-Id!")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
    }

    @Test
    void signUp_CSRF토큰없음_403() throws Exception {
        mockMvc.perform(post("/api/members").contentType(MediaType.APPLICATION_JSON).content(body("user_01")))
                .andExpect(status().isForbidden());
    }

    @Test
    void exists_가입된아이디_true() throws Exception {
        signUp("user_01");

        mockMvc.perform(get("/api/members/exists").param("loginId", "user_01"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.exists").value(true));
    }

    @Test
    void exists_없는아이디_false() throws Exception {
        mockMvc.perform(get("/api/members/exists").param("loginId", "nobody"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.exists").value(false));
    }

    @Test
    void exists_아이디형식오류_400() throws Exception {
        mockMvc.perform(get("/api/members/exists").param("loginId", "A!"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
    }

    @Test
    void me_로그인안함_401() throws Exception {
        mockMvc.perform(get("/api/members/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    private ResultActions signUp(String loginId) throws Exception {
        return mockMvc.perform(post("/api/members").with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(body(loginId)));
    }

    private String body(String loginId) {
        return """
                {"loginId":"%s","password":"password123","name":"홍길동",
                 "phone":"010-1234-5678","gender":"MALE"}
                """.formatted(loginId);
    }
}
