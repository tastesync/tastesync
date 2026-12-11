package com.ssafy.tastesync.restcontroller;

import java.util.List;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.ssafy.tastesync.common.ApiResponse;
import com.ssafy.tastesync.model.dto.request.TripCreateRequest;
import com.ssafy.tastesync.model.dto.request.TripUpdateRequest;
import com.ssafy.tastesync.model.dto.response.TripCreateResponse;
import com.ssafy.tastesync.model.dto.response.TripDetailResponse;
import com.ssafy.tastesync.model.dto.response.TripSummaryResponse;
import com.ssafy.tastesync.model.dto.response.TripUpdateResponse;
import com.ssafy.tastesync.model.service.TripService;
import com.ssafy.tastesync.security.LoginMember;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.RequiredArgsConstructor;

@Tag(name = "F03 여행")
@RestController
@RequestMapping("/api/trips")
@RequiredArgsConstructor
public class TripController {

    private final TripService tripService;

    @Operation(summary = "여행 생성", description = "만든 회원이 방장. 시작일 > 종료일 T004, 기간 초과 C001, 없는 시도 G002")
    @PostMapping
    public ApiResponse<TripCreateResponse> create(@AuthenticationPrincipal LoginMember loginMember,
                                                  @Valid @RequestBody TripCreateRequest request) {
        return ApiResponse.success(tripService.create(loginMember.mno(), request));
    }

    @Operation(summary = "내 여행 목록", description = "만든 여행과 참여한 여행, 최신순")
    @GetMapping
    public ApiResponse<List<TripSummaryResponse>> getMyTrips(@AuthenticationPrincipal LoginMember loginMember) {
        return ApiResponse.success(tripService.getMyTrips(loginMember.mno()));
    }

    @Operation(summary = "여행 상세", description = "참여자만. 참여자 목록과 일차별 일정 포함. 없으면 T001, 참여자가 아니면 A004")
    @GetMapping("/{tripId}")
    public ApiResponse<TripDetailResponse> getDetail(@AuthenticationPrincipal LoginMember loginMember,
                                                     @PathVariable Long tripId) {
        return ApiResponse.success(tripService.getDetail(loginMember.mno(), tripId));
    }

    @Operation(summary = "여행 정보 수정", description = "방장만. 제목·예산만 바꾸고 version 을 올린다. version 이 다르면 T007")
    @PutMapping("/{tripId}")
    public ApiResponse<TripUpdateResponse> update(@AuthenticationPrincipal LoginMember loginMember,
                                                  @PathVariable Long tripId,
                                                  @Valid @RequestBody TripUpdateRequest request) {
        return ApiResponse.success(tripService.update(loginMember.mno(), tripId, request));
    }

    /** 화면 api/trip.js 와 이름을 맞추려고 deleteTrip 으로 짓는다. (JS 에서 delete 는 함수 이름으로 못 쓴다) */
    @Operation(summary = "여행 삭제", description = "방장만. 일정·참여자·초대·선호가 함께 지워진다. version 이 다르면 T007")
    @DeleteMapping("/{tripId}")
    public ApiResponse<Void> deleteTrip(@AuthenticationPrincipal LoginMember loginMember,
                                        @PathVariable Long tripId,
                                        @RequestParam @PositiveOrZero Long expectedVersion) {
        tripService.delete(loginMember.mno(), tripId, expectedVersion);
        return ApiResponse.success();
    }
}
