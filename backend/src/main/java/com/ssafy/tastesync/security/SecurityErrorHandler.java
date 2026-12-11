package com.ssafy.tastesync.security;

import java.io.IOException;

import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

import com.ssafy.tastesync.common.ResCode;
import com.ssafy.tastesync.common.ApiResponse;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import tools.jackson.databind.json.JsonMapper;

/**
 * Spring Security 단계의 실패를 ApiResponse 형식으로 응답한다.
 * 로그인 안 함 A001, 토큰 만료 A002, 잘못된 토큰 A003, 권한 없음 A004.
 * <p>
 * 필터에서 난 예외는 DispatcherServlet 앞에서 일어나므로 GlobalExceptionHandler(@RestControllerAdvice)가 잡지 못한다.
 * 그래서 인증·인가 실패는 이 클래스 한 곳에서 응답한다.
 */
@Component
@RequiredArgsConstructor
public class SecurityErrorHandler implements AuthenticationEntryPoint, AccessDeniedHandler {

    private final JsonMapper jsonMapper;

    /** 로그인이 필요한 API 를 인증 없이 호출한 경우. 토큰 검증 필터가 남긴 원인 코드가 있으면 그 코드로 응답한다. */
    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response, AuthenticationException e)
            throws IOException {
        Object cause = request.getAttribute(JwtAuthenticationFilter.AUTH_ERROR_ATTRIBUTE);
        write(response, cause instanceof ResCode code ? code : ResCode.A001);
    }

    /** 로그인은 했지만 권한(ROLE)이 부족한 경우. */
    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response, AccessDeniedException e)
            throws IOException {
        write(response, ResCode.A004);
    }

    private void write(HttpServletResponse response, ResCode resCode) throws IOException {
        response.setStatus(resCode.getHttpStatus().value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        jsonMapper.writeValue(response.getWriter(), ApiResponse.fail(resCode));
    }
}
