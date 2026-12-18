package com.seongbe.ticketing.member.service;

import com.seongbe.ticketing.member.dto.MemberCredential;
import com.seongbe.ticketing.member.dto.MemberResponse;
import com.seongbe.ticketing.member.dto.SignUpRequest;
import java.util.Optional;

public interface MemberService {

    MemberResponse signUp(SignUpRequest request);

    boolean existsByLoginId(String loginId);

    MemberResponse getMember(Long memberId);

    Optional<MemberCredential> findCredential(String loginId);
}
