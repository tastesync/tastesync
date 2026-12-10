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

    public String createAccessToken(Long mno, String role) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(String.valueOf(mno))
                .claim(ROLE_CLAIM, role)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(validity)))
                .signWith(secretKey)
                .compact();
    }

    /**
     * @throws BusinessException 만료되면 A002, 그 밖에 잘못된 토큰이면 A003
     */
    public LoginMember parse(String token) {
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(secretKey)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            return new LoginMember(Long.valueOf(claims.getSubject()), claims.get(ROLE_CLAIM, String.class));
        } catch (ExpiredJwtException e) {
            throw new BusinessException(ResCode.A002);
        } catch (JwtException | IllegalArgumentException e) {
            throw new BusinessException(ResCode.A003);
        }
    }
}
