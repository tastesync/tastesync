package com.ssafy.tastesync.security;

import java.io.IOException;
import java.util.List;

import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import com.ssafy.tastesync.common.BusinessException;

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

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header != null && header.startsWith(BEARER_PREFIX)) {
            try {
                LoginMember member = jwtTokenProvider.parse(header.substring(BEARER_PREFIX.length()));
                var authorities = List.of(new SimpleGrantedAuthority("ROLE_" + member.role()));
                var authentication = new UsernamePasswordAuthenticationToken(member, null, authorities);
                SecurityContextHolder.getContext().setAuthentication(authentication);
            } catch (BusinessException e) {
                request.setAttribute(AUTH_ERROR_ATTRIBUTE, e.getResCode());
            }
        }
        chain.doFilter(request, response);
    }
}
