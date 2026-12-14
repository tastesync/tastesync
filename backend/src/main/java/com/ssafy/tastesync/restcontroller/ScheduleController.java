package com.ssafy.tastesync.restcontroller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.ssafy.tastesync.common.ApiResponse;
import com.ssafy.tastesync.model.dto.request.ItemCreateRequest;
import com.ssafy.tastesync.model.dto.request.ItemOrderRequest;
import com.ssafy.tastesync.model.dto.request.ItemUpdateRequest;
import com.ssafy.tastesync.model.dto.response.ScheduleChangeResponse;
import com.ssafy.tastesync.model.service.ScheduleService;
import com.ssafy.tastesync.security.LoginMember;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.RequiredArgsConstructor;

/**
 * F04 일정 편집. 참여자 누구나 쓸 수 있고, 성공하면 새 version 과 바뀐 일차를 돌려준다.
 * 공통 오류: 여행 없음 T001, 참여자 아님 A004, version 다름 T007.
 */
@Tag(name = "F04 일정")
@RestController
@RequestMapping("/api/trips/{tripId}")
@RequiredArgsConstructor
public class ScheduleController {

    private final ScheduleService scheduleService;

    @Operation(summary = "항목 추가",
            description = "그 일차의 마지막 순서로 넣는다. 다른 여행의 일차 T002, 장소명 없음·좌표 하나만 C001. "
                    + "관광지 항목은 장소명·주소·좌표를 관광지 값으로 채우고, 없는 관광지 G001·카카오 장소 ID 를 함께 보내면 C001")
    @PostMapping("/days/{dayId}/items")
    public ApiResponse<ScheduleChangeResponse> create(@AuthenticationPrincipal LoginMember loginMember,
                                                      @PathVariable Long tripId, @PathVariable Long dayId,
                                                      @Valid @RequestBody ItemCreateRequest request) {
        return ApiResponse.success(scheduleService.create(loginMember.mno(), tripId, dayId, request));
    }

    @Operation(summary = "항목 수정",
            description = "모든 값을 바꾼다. dayId 가 다른 일차면 그 일차 마지막으로 옮기고 두 일차를 돌려준다. "
                    + "다른 여행의 항목 T003, 일차 T002")
    @PutMapping("/items/{itemId}")
    public ApiResponse<ScheduleChangeResponse> update(@AuthenticationPrincipal LoginMember loginMember,
                                                      @PathVariable Long tripId, @PathVariable Long itemId,
                                                      @Valid @RequestBody ItemUpdateRequest request) {
        return ApiResponse.success(scheduleService.update(loginMember.mno(), tripId, itemId, request));
    }

    /** 화면 api/schedule.js 와 이름을 맞추려고 deleteItem 으로 짓는다. (JS 에서 delete 는 함수 이름으로 못 쓴다) */
    @Operation(summary = "항목 삭제", description = "남은 항목의 순서를 1부터 다시 매긴다. 다른 여행의 항목 T003")
    @DeleteMapping("/items/{itemId}")
    public ApiResponse<ScheduleChangeResponse> deleteItem(@AuthenticationPrincipal LoginMember loginMember,
                                                          @PathVariable Long tripId, @PathVariable Long itemId,
                                                          @RequestParam @PositiveOrZero Long expectedVersion) {
        return ApiResponse.success(scheduleService.deleteItem(loginMember.mno(), tripId, itemId, expectedVersion));
    }

    @Operation(summary = "순서 변경",
            description = "그 일차의 모든 항목 번호를 새 순서대로 받는다. 중복·누락·다른 일차의 번호는 T005")
    @PatchMapping("/days/{dayId}/items/order")
    public ApiResponse<ScheduleChangeResponse> changeOrder(@AuthenticationPrincipal LoginMember loginMember,
                                                           @PathVariable Long tripId, @PathVariable Long dayId,
                                                           @Valid @RequestBody ItemOrderRequest request) {
        return ApiResponse.success(scheduleService.changeOrder(loginMember.mno(), tripId, dayId, request));
    }
}
