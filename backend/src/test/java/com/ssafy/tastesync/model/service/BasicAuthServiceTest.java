package com.ssafy.tastesync.model.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.ssafy.tastesync.common.BusinessException;
import com.ssafy.tastesync.common.ResCode;
import com.ssafy.tastesync.model.dao.MemberDao;
import com.ssafy.tastesync.model.dto.Member;
import com.ssafy.tastesync.model.dto.request.LoginRequest;
import com.ssafy.tastesync.model.dto.request.PasswordChangeRequest;
import com.ssafy.tastesync.model.dto.response.LoginResponse;
import com.ssafy.tastesync.security.JwtTokenProvider;
import com.ssafy.tastesync.security.LoginMember;

@ExtendWith(MockitoExtension.class)
class BasicAuthServiceTest {

    private static final String SECRET = "test-secret-key-that-is-at-least-32-bytes-long";

    @Mock
    private MemberDao memberDao;

    private final PasswordEncoder passwordEncoder = spy(new BCryptPasswordEncoder(4));
    private final JwtTokenProvider jwtTokenProvider = new JwtTokenProvider(SECRET, 60);
    private BasicAuthService authService;

    @BeforeEach
    void setUp() {
        authService = new BasicAuthService(memberDao, passwordEncoder, jwtTokenProvider, 60);
    }

    @Test
    void login_validCredentials_returnsToken() {
        Member member = member(7L, "password123");
        given(memberDao.findByEmail("user@example.com")).willReturn(member);

        LoginResponse response = authService.login(new LoginRequest(" User@Example.com ", "password123"));

        assertThat(response.tokenType()).isEqualTo("Bearer");
        assertThat(response.expiresIn()).isEqualTo(3600);
        assertThat(response.member().mno()).isEqualTo(7L);
        assertThat(jwtTokenProvider.parse(response.accessToken())).isEqualTo(new LoginMember(7L, "USER"));
    }

    @Test
    void login_wrongPassword_throwsA005() {
        Member member = member(7L, "password123");
        given(memberDao.findByEmail("user@example.com")).willReturn(member);

        assertThatThrownBy(() -> authService.login(new LoginRequest("user@example.com", "wrong-password")))
                .isInstanceOf(BusinessException.class)
                .extracting("resCode").isEqualTo(ResCode.A005);
    }

    @Test
    void login_unknownEmail_throwsA005AndStillChecksPassword() {
        given(memberDao.findByEmail("nobody@example.com")).willReturn(null);

        assertThatThrownBy(() -> authService.login(new LoginRequest("nobody@example.com", "password123")))
                .isInstanceOf(BusinessException.class)
                .extracting("resCode").isEqualTo(ResCode.A005);
        verify(passwordEncoder).matches(eq("password123"), anyString());
    }

    @Test
    void login_afterPasswordChange_acceptsOnlyNewPassword() {
        Member member = member(7L, "old-password");
        given(memberDao.findById(7L)).willReturn(member);
        given(memberDao.findByEmail("user@example.com")).willReturn(member);
        // 저장되는 새 해시를 회원 객체에 반영해 DB 갱신을 흉내 낸다.
        given(memberDao.updatePassword(eq(7L), anyString())).willAnswer(invocation -> {
            member.setPasswordHash(invocation.getArgument(1));
            return 1;
        });
        MemberService memberService = new BasicMemberService(memberDao, passwordEncoder, null, null, null);

        memberService.changePassword(7L, new PasswordChangeRequest("old-password", "new-password"));

        assertThat(authService.login(new LoginRequest("user@example.com", "new-password")).member().mno())
                .isEqualTo(7L);
        assertThatThrownBy(() -> authService.login(new LoginRequest("user@example.com", "old-password")))
                .isInstanceOf(BusinessException.class)
                .extracting("resCode").isEqualTo(ResCode.A005);
    }

    private Member member(Long mno, String rawPassword) {
        Member member = Member.newUser("user@example.com", passwordEncoder.encode(rawPassword), "소영");
        member.setMno(mno);
        return member;
    }
}
