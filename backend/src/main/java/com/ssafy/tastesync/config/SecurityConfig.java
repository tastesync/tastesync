package com.ssafy.tastesync.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import com.ssafy.tastesync.model.dao.MemberDao;
import com.ssafy.tastesync.security.JwtAuthenticationFilter;
import com.ssafy.tastesync.security.JwtTokenProvider;
import com.ssafy.tastesync.security.SecurityErrorHandler;

import lombok.RequiredArgsConstructor;

/**
 * 로그인 없이 쓸 수 있는 API 는 아래 PUBLIC_* 목록에 둔다. 나머지는 모두 로그인이 필요하다.
 * 여행 참여자·방장·작성자 검사는 Service 에서 TripAccessService 로 한다.
 * 화면과 API 를 같은 도메인으로 제공하므로(로컬은 Vite 프록시) CORS 설정은 두지 않는다.
 */
@Configuration
@RequiredArgsConstructor
public class SecurityConfig {

    private static final String[] PUBLIC_ANY = {
            "/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**",
            "/actuator/health", "/error", "/uploads/**"
    };
    private static final String[] PUBLIC_GET = {
            "/api/members/check-email",
            "/api/attractions", "/api/attractions/*",
            "/api/regions/**", "/api/content-types", "/api/interest-tags",
            "/api/posts", "/api/posts/*"
    };
    private static final String[] PUBLIC_POST = {
            "/api/members", "/api/auth/login"
    };

    private final JwtTokenProvider jwtTokenProvider;
    private final MemberDao memberDao;
    private final SecurityErrorHandler securityErrorHandler;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                // 쿠키·세션을 쓰지 않고 Authorization 헤더로 토큰을 보내므로 CSRF 보호를 끈다.
                .csrf(AbstractHttpConfigurer::disable)
                // REST API 이므로 기본 로그인 폼과 HTTP Basic 인증을 쓰지 않는다. 로그인은 AuthController 가 한다.
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                // 세션을 만들지 않는다. 요청마다 토큰으로 회원을 확인한다.
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                // 위 PUBLIC_* 경로는 바로 통과시키고, 나머지는 인증을 요구한다.
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(PUBLIC_ANY).permitAll()
                        .requestMatchers(HttpMethod.GET, PUBLIC_GET).permitAll()
                        .requestMatchers(HttpMethod.POST, PUBLIC_POST).permitAll()
                        // 관리자 API 는 members.role 이 ADMIN 인 회원만. 아니면 A004(403) (명세 인증, F14)
                        .requestMatchers("/api/admin/**").hasRole("ADMIN")
                        .anyRequest().authenticated())
                // 인증·인가 실패 응답은 SecurityErrorHandler 한 곳에서 만든다.
                .exceptionHandling(handler -> handler
                        .authenticationEntryPoint(securityErrorHandler)
                        .accessDeniedHandler(securityErrorHandler))
                // 토큰 검증 필터는 UsernamePasswordAuthenticationFilter 앞에 둔다.
                // 서블릿 필터로 두 번 등록되지 않도록 빈으로 만들지 않고 여기서 생성한다.
                .addFilterBefore(new JwtAuthenticationFilter(jwtTokenProvider, memberDao::existsById),
                        UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    /**
     * 비밀번호는 BCrypt 로 단방향 암호화한다. 같은 비밀번호도 매번 다른 해시가 나오므로 비교는 matches 로 한다.
     * DelegatingPasswordEncoder 는 "{bcrypt}" 접두어가 붙어 members.password_hash(VARCHAR 60)를 넘기므로 쓰지 않는다.
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
