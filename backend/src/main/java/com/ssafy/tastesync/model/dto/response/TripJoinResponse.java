package com.ssafy.tastesync.model.dto.response;

import java.time.LocalDateTime;

import com.ssafy.tastesync.model.dto.TripMember;
import com.ssafy.tastesync.model.dto.enums.TripRole;

/**
 * 참여 결과. 이미 참여한 회원이면 기존 참여 정보와 alreadyJoined = true 를 돌려준다(오류가 아니다).
 * 화면은 tripId 로 여행 작업 화면에 들어간다.
 */
public record TripJoinResponse(Long tripId, TripRole role, LocalDateTime joinedAt, boolean alreadyJoined) {

    public static TripJoinResponse of(TripMember member, boolean alreadyJoined) {
        return new TripJoinResponse(member.getTripId(), member.getRole(), member.getJoinedAt(), alreadyJoined);
    }
}
