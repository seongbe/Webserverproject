package com.seongbe.ticketing.member.dto;

import com.seongbe.ticketing.member.domain.Member;
import com.seongbe.ticketing.member.domain.Role;

/** 로그인 인증 전용. API 응답으로 내보내지 않는다 */
public record MemberCredential(Long memberId, String loginId, String passwordHash, Role role) {

    public static MemberCredential from(Member member) {
        return new MemberCredential(member.getId(), member.getLoginId(), member.getPasswordHash(), member.getRole());
    }

    @Override
    public String toString() {
        return "MemberCredential[memberId=" + memberId + ", loginId=" + loginId + "]";
    }
}
