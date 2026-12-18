package com.ssafy.tastesync.restcontroller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.ssafy.tastesync.common.ApiResponse;
import com.ssafy.tastesync.model.dto.request.TripJoinRequest;
import com.ssafy.tastesync.model.dto.response.InviteResponse;
import com.ssafy.tastesync.model.dto.response.TripJoinResponse;
import com.ssafy.tastesync.model.service.InviteService;
import com.ssafy.tastesync.security.LoginMember;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@Tag(name = "F06 초대·참여")
@RestController
@RequestMapping("/api/trips")
@RequiredArgsConstructor
public class InviteController {

    private final InviteService inviteService;

    @Operation(summary = "초대 코드 발급", description = "방장만. 8자 코드, 24시간 유효. 이전 코드는 즉시 만료. version 은 그대로")
    @PostMapping("/{tripId}/invites")
    public ApiResponse<InviteResponse> issue(@AuthenticationPrincipal LoginMember loginMember,
                                             @PathVariable Long tripId) {
        return ApiResponse.success(inviteService.issue(loginMember.mno(), tripId));
    }

    @Operation(summary = "초대 코드로 참여",
            description = "로그인 회원. 없거나 만료·형식이 틀린 코드 T006, 인원 초과 T008. 이미 참여했으면 alreadyJoined = true 로 성공")
    @PostMapping("/join")
    public ApiResponse<TripJoinResponse> join(@AuthenticationPrincipal LoginMember loginMember,
                                              @Valid @RequestBody TripJoinRequest request) {
        return ApiResponse.success(inviteService.join(loginMember.mno(), request.code()));
    }
}
