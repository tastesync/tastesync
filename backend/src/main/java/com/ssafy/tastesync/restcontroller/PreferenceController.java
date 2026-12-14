package com.ssafy.tastesync.restcontroller;

import java.util.List;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.ssafy.tastesync.common.ApiResponse;
import com.ssafy.tastesync.model.dto.request.PreferenceRequest;
import com.ssafy.tastesync.model.dto.response.InterestTagResponse;
import com.ssafy.tastesync.model.dto.response.MemberPreferenceResponse;
import com.ssafy.tastesync.model.service.PreferenceService;
import com.ssafy.tastesync.security.LoginMember;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@Tag(name = "F07 동행자 선호")
@RestController
@RequiredArgsConstructor
public class PreferenceController {

    private final PreferenceService preferenceService;

    @Operation(summary = "관심 분야 태그 목록", description = "로그인 없이. 9개")
    @GetMapping("/api/interest-tags")
    public ApiResponse<List<InterestTagResponse>> getTags() {
        return ApiResponse.success(preferenceService.getTags());
    }

    @Operation(summary = "내 관심 분야 저장", description = "참여자 본인만. 1~3개, 목록에 없는 태그·같은 태그 중복 C001, "
            + "참여자가 아니면 A004. version 은 올리지 않는다")
    @PutMapping("/api/trips/{tripId}/preferences/me")
    public ApiResponse<MemberPreferenceResponse> saveMine(@AuthenticationPrincipal LoginMember loginMember,
                                                          @PathVariable Long tripId,
                                                          @Valid @RequestBody PreferenceRequest request) {
        return ApiResponse.success(preferenceService.saveMine(loginMember.mno(), tripId, request));
    }

    @Operation(summary = "참여자 전원의 관심 분야", description = "참여자만 (A004). 입력하지 않은 사람은 submitted=false")
    @GetMapping("/api/trips/{tripId}/preferences")
    public ApiResponse<List<MemberPreferenceResponse>> getAll(@AuthenticationPrincipal LoginMember loginMember,
                                                              @PathVariable Long tripId) {
        return ApiResponse.success(preferenceService.getAll(loginMember.mno(), tripId));
    }
}
