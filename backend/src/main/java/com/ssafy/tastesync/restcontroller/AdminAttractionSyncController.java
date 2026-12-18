package com.ssafy.tastesync.restcontroller;

import java.util.List;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.ssafy.tastesync.common.ApiResponse;
import com.ssafy.tastesync.model.dto.request.AttractionSyncRequest;
import com.ssafy.tastesync.model.dto.response.AttractionSyncLogResponse;
import com.ssafy.tastesync.model.dto.response.AttractionSyncResponse;
import com.ssafy.tastesync.model.service.AttractionSyncService;
import com.ssafy.tastesync.security.LoginMember;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;

/** F14 관광지 동기화. /api/admin/** 는 SecurityConfig 가 ADMIN 만 통과시킨다 (아니면 A004). */
@Tag(name = "F14 관광지 동기화")
@RestController
@RequiredArgsConstructor
public class AdminAttractionSyncController {

    private final AttractionSyncService attractionSyncService;

    @Operation(summary = "관광지 동기화 실행", description = "관리자만. 없는 시도 G002, 실행 중 G004(409), 관광공사 API 오류 G003(502)")
    @PostMapping("/api/admin/attraction-syncs")
    public ApiResponse<AttractionSyncResponse> sync(@AuthenticationPrincipal LoginMember member,
                                                    @Valid @RequestBody AttractionSyncRequest request) {
        return ApiResponse.success(attractionSyncService.sync(request.sidoCode(), request.isFullSync(), member.mno()));
    }

    @Operation(summary = "최근 동기화 기록", description = "관리자만. 기본 20건, 최대 100건")
    @GetMapping("/api/admin/attraction-syncs")
    public ApiResponse<List<AttractionSyncLogResponse>> getLogs(
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return ApiResponse.success(attractionSyncService.getRecentLogs(size));
    }
}
