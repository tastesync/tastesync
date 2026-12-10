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
    private final SecurityErrorHandler securityErrorHandler;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(PUBLIC_ANY).permitAll()
                        .requestMatchers(HttpMethod.GET, PUBLIC_GET).permitAll()
                        .requestMatchers(HttpMethod.POST, PUBLIC_POST).permitAll()
                        .anyRequest().authenticated())
                .exceptionHandling(handler -> handler
                        .authenticationEntryPoint(securityErrorHandler)
                        .accessDeniedHandler(securityErrorHandler))
                // 서블릿 필터로 두 번 등록되지 않도록 빈으로 만들지 않고 여기서 생성한다.
                .addFilterBefore(new JwtAuthenticationFilter(jwtTokenProvider), UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
