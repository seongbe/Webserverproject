package com.seongbe.ticketing.auth;

import com.seongbe.ticketing.auth.dto.LoginRequest;
import com.seongbe.ticketing.member.dto.MemberResponse;
import com.seongbe.ticketing.member.service.MemberService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextHolderStrategy;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 로그아웃은 SecurityConfig의 logout 필터가 처리한다 (POST /api/auth/logout → 204) */
@Tag(name = "인증")
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthenticationManager authenticationManager;
    private final SecurityContextRepository securityContextRepository;
    private final MemberService memberService;
    private final SecurityContextHolderStrategy securityContextHolderStrategy =
            SecurityContextHolder.getContextHolderStrategy();

    @Operation(summary = "로그인 (세션 발급)")
    @PostMapping("/login")
    public MemberResponse login(@Valid @RequestBody LoginRequest request,
                                HttpServletRequest httpRequest, HttpServletResponse httpResponse) {
        // 실패하면 AuthenticationException → GlobalExceptionHandler에서 401 INVALID_CREDENTIALS
        Authentication authentication = authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(request.loginId(), request.password()));

        // 세션 고정 공격 방지: 직접 로그인 처리 시 Security가 자동으로 해주지 않는다
        if (httpRequest.getSession(false) != null) {
            httpRequest.changeSessionId();
        }

        // Security 6은 SecurityContext를 세션에 자동 저장하지 않으므로 직접 저장한다 (설계 1.5)
        SecurityContext context = securityContextHolderStrategy.createEmptyContext();
        context.setAuthentication(authentication);
        securityContextHolderStrategy.setContext(context);
        securityContextRepository.saveContext(context, httpRequest, httpResponse);

        LoginMember loginMember = (LoginMember) authentication.getPrincipal();
        return memberService.getMember(loginMember.getMemberId());
    }
}
