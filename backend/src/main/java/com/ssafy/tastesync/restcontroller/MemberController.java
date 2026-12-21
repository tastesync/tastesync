package com.ssafy.tastesync.restcontroller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.ssafy.tastesync.common.ApiResponse;
import com.ssafy.tastesync.model.dto.request.MemberUpdateRequest;
import com.ssafy.tastesync.model.dto.request.MemberWithdrawRequest;
import com.ssafy.tastesync.model.dto.request.PasswordChangeRequest;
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

    @Operation(summary = "내 정보 수정", description = "이름만 바꾼다. 이메일·역할은 바꿀 수 없다.")
    @PatchMapping("/me")
    public ApiResponse<MemberResponse> updateMe(@AuthenticationPrincipal LoginMember loginMember,
                                                @Valid @RequestBody MemberUpdateRequest request) {
        return ApiResponse.success(memberService.updateMe(loginMember.mno(), request));
    }

    @Operation(summary = "비밀번호 변경", description = "현재 비밀번호가 틀리면 M003. 이미 발급한 토큰은 그대로 쓸 수 있다.")
    @PutMapping("/me/password")
    public ApiResponse<Void> changePassword(@AuthenticationPrincipal LoginMember loginMember,
                                            @Valid @RequestBody PasswordChangeRequest request) {
        memberService.changePassword(loginMember.mno(), request);
        return ApiResponse.success();
    }

    @Operation(summary = "회원 탈퇴", description = "비밀번호가 틀리면 M003, 방장인 여행이 있으면 M004(409), 관리자는 A004. "
            + "내 글과 사진, 참여 정보를 함께 지우고 되돌릴 수 없다. 탈퇴하면 이미 발급한 토큰도 쓸 수 없다(A003).")
    @DeleteMapping("/me")
    public ApiResponse<Void> withdraw(@AuthenticationPrincipal LoginMember loginMember,
                                      @Valid @RequestBody MemberWithdrawRequest request) {
        memberService.withdraw(loginMember.mno(), request);
        return ApiResponse.success();
    }
}
