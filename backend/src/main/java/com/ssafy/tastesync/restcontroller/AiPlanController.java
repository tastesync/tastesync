package com.ssafy.tastesync.restcontroller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.ssafy.tastesync.common.ApiResponse;
import com.ssafy.tastesync.model.dto.request.AiPlanCreateRequest;
import com.ssafy.tastesync.model.dto.request.AiPlanStart;
import com.ssafy.tastesync.model.dto.request.PlanApplyRequest;
import com.ssafy.tastesync.model.dto.response.AiPlanResponse;
import com.ssafy.tastesync.model.dto.response.ScheduleChangeResponse;
import com.ssafy.tastesync.model.service.AiPlanService;
import com.ssafy.tastesync.model.service.PlanApplyService;
import com.ssafy.tastesync.security.LoginMember;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/**
 * AI 대안과 방장 확정 (설계 그림 3-21).
 */
@Tag(name = "F08·F11 AI 대안과 방장 확정")
@RestController
@RequiredArgsConstructor
public class AiPlanController {

    private final AiPlanService aiPlanService;
    private final PlanApplyService planApplyService;

    @Operation(summary = "AI 대안 2개 생성", description = "방장만 (A004). 저장하지 않는다. 본문(출발지)은 선택이다. "
            + "출발지가 있으면 그 근처에서 고르고, 근처에 장소가 모자라면 출발지 없이 고른다(startApplied=false). "
            + "출발지 값 오류 C001, 다른 여행의 일차 T002, "
            + "하루 20회 초과 I005, 후보 5곳 미만 I006, 형식 오류 I002, 30초 초과 I003, 공급자 오류 I001")
    @PostMapping("/api/trips/{tripId}/days/{dayId}/ai-plans")
    public ApiResponse<AiPlanResponse> create(@AuthenticationPrincipal LoginMember member,
                                              @PathVariable Long tripId,
                                              @PathVariable Long dayId,
                                              @Valid @RequestBody(required = false) AiPlanCreateRequest request) {
        AiPlanStart start = request == null ? null : request.start();
        return ApiResponse.success(aiPlanService.create(member.mno(), tripId, dayId, start));
    }

    @Operation(summary = "AI 대안 하나로 일차 확정", description = "방장만 (A004). 장소 정보는 DB 에서 다시 채운다. "
            + "항목 4~6개·값 빠짐 C001, 다른 여행의 일차 T002, 없는 관광지 G001, "
            + "검진 ERROR I004(422, body 에 검진 결과), version 다름 T007(409)")
    @PostMapping("/api/trips/{tripId}/days/{dayId}/apply")
    public ApiResponse<ScheduleChangeResponse> apply(@AuthenticationPrincipal LoginMember member,
                                                     @PathVariable Long tripId,
                                                     @PathVariable Long dayId,
                                                     @Valid @RequestBody PlanApplyRequest request) {
        return ApiResponse.success(planApplyService.apply(member.mno(), tripId, dayId, request));
    }
}
