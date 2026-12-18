package com.seongbe.ticketing.member.dto;

import com.seongbe.ticketing.member.domain.Gender;
import com.seongbe.ticketing.member.domain.Member;

public record MemberResponse(Long id, String loginId, String name, String phone, Gender gender) {

    public static MemberResponse from(Member member) {
        return new MemberResponse(member.getId(), member.getLoginId(), member.getName(),
                member.getPhone(), member.getGender());
    }
}
