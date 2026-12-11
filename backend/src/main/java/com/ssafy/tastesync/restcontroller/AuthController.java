package com.ssafy.tastesync.restcontroller;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.ssafy.tastesync.common.ApiResponse;
import com.ssafy.tastesync.model.dto.request.LoginRequest;
import com.ssafy.tastesync.model.dto.response.LoginResponse;
import com.ssafy.tastesync.model.service.AuthService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@Tag(name = "F01 인증")
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @Operation(summary = "로그인", description = "회원이 없거나 비밀번호가 틀리면 모두 A005")
    @PostMapping("/login")
    public ApiResponse<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        return ApiResponse.success(authService.login(request));
    }

    /**
     * 서버에 저장한 토큰(세션, Refresh Token)이 없으므로 서버에서 지울 것이 없다.
     * 클라이언트가 저장한 Access Token 을 지우면 로그아웃이 끝난다.
     * 지운 토큰도 만료 시각(60분)까지는 유효하다는 점은 받아들인다.
     */
    @Operation(summary = "로그아웃", description = "서버는 아무것도 하지 않는다. 클라이언트가 토큰을 지운다.")
    @PostMapping("/logout")
    public ApiResponse<Void> logout() {
        return ApiResponse.success();
    }
}
