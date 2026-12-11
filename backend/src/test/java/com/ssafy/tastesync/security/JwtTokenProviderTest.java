package com.ssafy.tastesync.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

import com.ssafy.tastesync.common.BusinessException;
import com.ssafy.tastesync.common.ResCode;

class JwtTokenProviderTest {

    private static final String SECRET = "test-secret-key-that-is-at-least-32-bytes-long";

    @Test
    void parse_validToken_returnsLoginMember() {
        JwtTokenProvider provider = new JwtTokenProvider(SECRET, 60);

        LoginMember member = provider.parse(provider.createAccessToken(7L, "USER"));

        assertThat(member).isEqualTo(new LoginMember(7L, "USER"));
    }

    @Test
    void parse_expiredToken_throwsA002() {
        JwtTokenProvider provider = new JwtTokenProvider(SECRET, -1); // 지난 시간으로 토큰 생성
        String token = provider.createAccessToken(7L, "USER");

        assertThatThrownBy(() -> provider.parse(token))
                .isInstanceOf(BusinessException.class)
                .extracting("resCode").isEqualTo(ResCode.A002);
    }

    @Test
    void parse_tamperedToken_throwsA003() {
        JwtTokenProvider provider = new JwtTokenProvider(SECRET, 60);
        String token = provider.createAccessToken(7L, "USER") + "x"; // 서명 부분을 훼손한 토큰

        assertThatThrownBy(() -> provider.parse(token))
                .isInstanceOf(BusinessException.class)
                .extracting("resCode").isEqualTo(ResCode.A003);
    }

    @Test
    void constructor_shortSecret_throwsIllegalState() {
        assertThatThrownBy(() -> new JwtTokenProvider("short", 60))
                .isInstanceOf(IllegalStateException.class);
    }
}
