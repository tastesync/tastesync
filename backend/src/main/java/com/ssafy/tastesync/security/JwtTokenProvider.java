package com.ssafy.tastesync.security;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;

import javax.crypto.SecretKey;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.ssafy.tastesync.common.BusinessException;
import com.ssafy.tastesync.common.ResCode;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

/**
 * Access Token 발급과 검증. Refresh Token 은 쓰지 않는다.
 * 설정: jwt.secret (.env 의 JWT_SECRET, 32바이트 이상), jwt.validity-minutes (기본 60)
 */
@Component
public class JwtTokenProvider {

    private static final String ROLE_CLAIM = "role";
    private static final int MIN_SECRET_BYTES = 32;

    private final SecretKey secretKey;
    private final Duration validity;

    public JwtTokenProvider(@Value("${jwt.secret}") String secret,
                            @Value("${jwt.validity-minutes}") long validityMinutes) {
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < MIN_SECRET_BYTES) {
            throw new IllegalStateException("JWT_SECRET 이 비어 있거나 32바이트보다 짧습니다. 최상위 .env 를 확인하세요.");
        }
        this.secretKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.validity = Duration.ofMinutes(validityMinutes);
    }

    /**
     * JWT 를 만들어 반환한다. 토큰과 비밀키는 로그로 남기지 않는다.
     *
     * @param mno  회원 번호. subject(토큰의 제목)에 넣는다.
     * @param role 전역 권한(USER, ADMIN). claim(key-value 쌍)으로 넣는다. null 은 직렬화할 수 없으므로 반드시 값을 넘긴다.
     */
    public String createAccessToken(Long mno, String role) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(String.valueOf(mno))               // 제목 설정
                .claim(ROLE_CLAIM, role)                    // claim(key-value 쌍) 추가
                .issuedAt(Date.from(now))                   // 발급 시각
                .expiration(Date.from(now.plus(validity)))  // 만료 시각 설정
                .signWith(secretKey)                        // 비밀키로 서명 (키 길이에 맞는 HMAC-SHA 알고리즘이 정해진다)
                .compact();                                 // 문자열로 직렬화
    }

    /**
     * 토큰을 검증하고 claim 정보로 로그인 회원을 만든다.
     * JWS(JSON Web Signature): JSON 으로 표현된 데이터에 붙인 디지털 서명. 서명을 확인해 위·변조를 막는다.
     *
     * @throws BusinessException 만료되면 A002 (ExpiredJwtException: 형식은 맞지만 유효기간이 지난 경우),
     *                           그 밖에 잘못된 토큰이면 A003 (MalformedJwtException: 형식이 잘못된 경우,
     *                           SignatureException: 훼손되었거나 다른 키로 서명된 경우)
     */
    public LoginMember parse(String token) {
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(secretKey)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            // 검증을 통과했으므로 claim 의 정보는 신뢰할 수 있다.
            return new LoginMember(Long.valueOf(claims.getSubject()), claims.get(ROLE_CLAIM, String.class));
        } catch (ExpiredJwtException e) {
            throw new BusinessException(ResCode.A002);
        } catch (JwtException | IllegalArgumentException e) {
            throw new BusinessException(ResCode.A003);
        }
    }
}
