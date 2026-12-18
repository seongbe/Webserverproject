package com.seongbe.ticketing.auth;

import com.seongbe.ticketing.member.domain.Role;
import com.seongbe.ticketing.member.dto.MemberCredential;
import java.util.Collection;
import java.util.List;
import lombok.Getter;
import org.springframework.security.core.CredentialsContainer;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

/** 세션에 저장되는 로그인 사용자. 인증이 끝나면 비밀번호 해시를 지운다 (CredentialsContainer) */
@Getter
public class LoginMember implements UserDetails, CredentialsContainer {

    private final Long memberId;
    private final String loginId;
    private final Role role;
    private String passwordHash;

    public LoginMember(MemberCredential credential) {
        this.memberId = credential.memberId();
        this.loginId = credential.loginId();
        this.role = credential.role();
        this.passwordHash = credential.passwordHash();
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
    }

    @Override
    public String getPassword() {
        return passwordHash;
    }

    @Override
    public String getUsername() {
        return loginId;
    }

    @Override
    public void eraseCredentials() {
        this.passwordHash = null;
    }

    @Override
    public String toString() {
        return "LoginMember[memberId=" + memberId + ", loginId=" + loginId + "]";
    }
}
