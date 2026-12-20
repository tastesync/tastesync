package com.ssafy.tastesync.security;

import java.io.IOException;
import java.util.List;
import java.util.function.Predicate;

import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import com.ssafy.tastesync.common.BusinessException;
import com.ssafy.tastesync.common.ResCode;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;

/**
 * Authorization: Bearer {token} 헤더를 읽어 로그인 회원을 SecurityContext 에 넣는다.
 * 토큰이 잘못되면 원인 코드(A002·A003)를 요청 속성에 남기고 그대로 넘긴다.
 * 로그인이 필요한 API 라면 {@link SecurityErrorHandler} 가 그 코드로 응답한다.
 * 서블릿 필터로 두 번 등록되지 않도록 빈으로 만들지 않고 SecurityConfig 에서 생성한다.
 */
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    public static final String AUTH_ERROR_ATTRIBUTE = "authError";
    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtTokenProvider jwtTokenProvider;
    /** 회원 번호로 회원이 아직 있는지 확인한다. security 는 dao 를 직접 쓰지 않으므로 SecurityConfig 가 넘겨준다. */
    private final Predicate<Long> memberExists;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String token = extractToken(request);
        // 1. 토큰이 있을 때만 검증한다. (로그인·회원가입처럼 토큰이 없는 요청은 인증하지 않고 넘긴다)
        if (token != null) {
            try {
                // 2. 토큰을 검증한다. 예외 없이 claim 을 꺼냈다면 회원 정보는 신뢰할 수 있다.
                LoginMember member = jwtTokenProvider.parse(token);
                // 탈퇴한 회원의 토큰은 만료 전이어도 쓸 수 없다.
                if (!memberExists.test(member.mno())) {
                    throw new BusinessException(ResCode.A003);
                }
                // 3. 인증 객체(UsernamePasswordAuthenticationToken)를 만든다. 비밀번호(credentials)는 담지 않는다.
                var authorities = List.of(new SimpleGrantedAuthority("ROLE_" + member.role()));
                var authentication = new UsernamePasswordAuthenticationToken(member, null, authorities);
                // 4. SecurityContextHolder 에 저장한다. 이후 Controller 는 @AuthenticationPrincipal 로 꺼낸다.
                SecurityContextHolder.getContext().setAuthentication(authentication);
            } catch (BusinessException e) {
                // 여기서 바로 응답하지 않는다. 공개 API 는 잘못된 토큰이 붙어 와도 그대로 쓸 수 있어야 한다.
                request.setAttribute(AUTH_ERROR_ATTRIBUTE, e.getResCode());
            }
        }
        // 5. 다음 필터로 요청을 넘긴다.
        chain.doFilter(request, response);
    }

    /**
     * Authorization 헤더가 "Bearer " 로 시작하면 그 뒤의 토큰을, 아니면 null 을 반환한다.
     */
    private String extractToken(HttpServletRequest request) {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header != null && header.startsWith(BEARER_PREFIX)) {
            return header.substring(BEARER_PREFIX.length());
        }
        return null;
    }
}
