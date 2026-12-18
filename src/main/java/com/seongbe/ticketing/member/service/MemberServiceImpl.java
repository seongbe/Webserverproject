package com.seongbe.ticketing.member.service;

import com.seongbe.ticketing.global.exception.BusinessException;
import com.seongbe.ticketing.global.exception.ErrorCode;
import com.seongbe.ticketing.member.domain.Member;
import com.seongbe.ticketing.member.dto.MemberCredential;
import com.seongbe.ticketing.member.dto.MemberResponse;
import com.seongbe.ticketing.member.dto.SignUpRequest;
import com.seongbe.ticketing.member.repository.MemberRepository;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MemberServiceImpl implements MemberService {

    private final MemberRepository memberRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional
    public MemberResponse signUp(SignUpRequest request) {
        if (memberRepository.existsByLoginId(request.loginId())) {
            throw new BusinessException(ErrorCode.DUPLICATE_LOGIN_ID);
        }
        Member member = Member.createUser(request.loginId(), passwordEncoder.encode(request.password()),
                request.name(), request.phone(), request.gender());
        try {
            // 동시 가입: 중복확인을 둘 다 통과해도 login_id UK가 막는다 (설계 6.5)
            return MemberResponse.from(memberRepository.saveAndFlush(member));
        } catch (DataIntegrityViolationException e) {
            throw new BusinessException(ErrorCode.DUPLICATE_LOGIN_ID);
        }
    }

    @Override
    public boolean existsByLoginId(String loginId) {
        return memberRepository.existsByLoginId(loginId);
    }

    @Override
    public MemberResponse getMember(Long memberId) {
        return memberRepository.findById(memberId)
                .map(MemberResponse::from)
                .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED));
    }

    @Override
    public Optional<MemberCredential> findCredential(String loginId) {
        return memberRepository.findByLoginId(loginId).map(MemberCredential::from);
    }
}
