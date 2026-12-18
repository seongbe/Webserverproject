package com.seongbe.ticketing.member.controller;

import com.seongbe.ticketing.auth.LoginMember;
import com.seongbe.ticketing.member.dto.ExistsResponse;
import com.seongbe.ticketing.member.dto.MemberResponse;
import com.seongbe.ticketing.member.dto.MemberValidation;
import com.seongbe.ticketing.member.dto.SignUpRequest;
import com.seongbe.ticketing.member.service.MemberService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "회원")
@RestController
@RequestMapping("/api/members")
@RequiredArgsConstructor
public class MemberController {

    private final MemberService memberService;

    @Operation(summary = "회원가입")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MemberResponse signUp(@Valid @RequestBody SignUpRequest request) {
        return memberService.signUp(request);
    }

    @Operation(summary = "아이디 중복확인")
    @GetMapping("/exists")
    public ExistsResponse exists(
            @RequestParam @Pattern(regexp = MemberValidation.LOGIN_ID_REGEX) String loginId) {
        return new ExistsResponse(memberService.existsByLoginId(loginId));
    }

    @Operation(summary = "내 정보 (로그인 필요)")
    @GetMapping("/me")
    public MemberResponse me(@AuthenticationPrincipal LoginMember loginMember) {
        return memberService.getMember(loginMember.getMemberId());
    }
}
