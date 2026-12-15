package com.ssafy.tastesync.restcontroller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import com.ssafy.tastesync.common.ApiResponse;
import com.ssafy.tastesync.model.dto.response.AiPlanResponse;
import com.ssafy.tastesync.model.service.AiPlanService;
import com.ssafy.tastesync.security.LoginMember;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/**
 * AI 대안 (설계 그림 3-21). 방장 확정 apply 는 6일차에 더한다.
 */
@Tag(name = "F08 AI 대안")
@RestController
@RequiredArgsConstructor
public class AiPlanController {

    private final AiPlanService aiPlanService;

    @Operation(summary = "AI 대안 2개 생성", description = "방장만 (A004). 저장하지 않는다. 다른 여행의 일차 T002, "
            + "하루 20회 초과 I005, 후보 5곳 미만 I006, 형식 오류 I002, 30초 초과 I003, 공급자 오류 I001")
    @PostMapping("/api/trips/{tripId}/days/{dayId}/ai-plans")
    public ApiResponse<AiPlanResponse> create(@AuthenticationPrincipal LoginMember member,
                                              @PathVariable Long tripId,
                                              @PathVariable Long dayId) {
        return ApiResponse.success(aiPlanService.create(member.mno(), tripId, dayId));
    }
}
