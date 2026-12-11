package com.ssafy.tastesync.model.dto.response;

import java.time.LocalDateTime;

import com.ssafy.tastesync.model.dto.TripMemberRow;
import com.ssafy.tastesync.model.dto.enums.TripRole;

/**
 * 여행 참여자 한 명. 이메일은 넣지 않는다.
 */
public record TripMemberResponse(Long mno, String name, TripRole role, LocalDateTime joinedAt) {

    public static TripMemberResponse from(TripMemberRow row) {
        return new TripMemberResponse(row.getMno(), row.getName(), row.getRole(), row.getJoinedAt());
    }
}
