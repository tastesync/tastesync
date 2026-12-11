package com.ssafy.tastesync.restcontroller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.ssafy.tastesync.common.ApiResponse;
import com.ssafy.tastesync.model.dto.request.SignupRequest;
import com.ssafy.tastesync.model.dto.response.EmailCheckResponse;
import com.ssafy.tastesync.model.dto.response.MemberResponse;
import com.ssafy.tastesync.model.service.MemberService;
import com.ssafy.tastesync.security.LoginMember;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;

@Tag(name = "F01 회원")
@RestController
@RequestMapping("/api/members")
@RequiredArgsConstructor
public class MemberController {

    private final MemberService memberService;

    @Operation(summary = "회원가입", description = "중복 이메일 M001. 가입 후 자동 로그인하지 않는다.")
    @PostMapping
    public ApiResponse<MemberResponse> create(@Valid @RequestBody SignupRequest request) {
        return ApiResponse.success(memberService.create(request));
    }

    @Operation(summary = "이메일 중복 확인")
    @GetMapping("/check-email")
    public ApiResponse<EmailCheckResponse> isEmailAvailable(
            @Parameter(example = "user@example.com")
            @RequestParam @NotBlank @Email @Size(max = 100) String email) {
        return ApiResponse.success(memberService.isEmailAvailable(email));
    }

    @Operation(summary = "내 정보", description = "회원이 없으면 M002")
    @GetMapping("/me")
    public ApiResponse<MemberResponse> getMe(@AuthenticationPrincipal LoginMember loginMember) {
        return ApiResponse.success(memberService.getMe(loginMember.mno()));
    }
}
