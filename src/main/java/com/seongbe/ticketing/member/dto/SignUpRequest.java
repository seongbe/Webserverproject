package com.seongbe.ticketing.member.dto;

import com.seongbe.ticketing.member.domain.Gender;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record SignUpRequest(
        @NotBlank @Pattern(regexp = MemberValidation.LOGIN_ID_REGEX, message = MemberValidation.LOGIN_ID_MESSAGE)
        String loginId,

        @NotBlank @Size(min = 8, max = 64, message = "비밀번호는 8~64자입니다.")
        String password,

        @NotBlank @Size(max = 50)
        String name,

        @NotBlank @Pattern(regexp = "^01[016789]-\\d{3,4}-\\d{4}$", message = "전화번호는 010-1234-5678 형식입니다.")
        String phone,

        @NotNull
        Gender gender
) {
    @Override
    public String toString() {
        // 비밀번호가 로그에 찍히지 않도록 제외한다
        return "SignUpRequest[loginId=" + loginId + ", name=" + name + "]";
    }
}
