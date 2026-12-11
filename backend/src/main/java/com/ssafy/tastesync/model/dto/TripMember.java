package com.ssafy.tastesync.model.dto;

import java.time.LocalDateTime;

import com.ssafy.tastesync.model.dto.enums.TripRole;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * trip_members 테이블. 여행 권한 검사의 기준이다. (TripAccessService 가 돌려준다)
 */
@Getter
@Setter
@NoArgsConstructor
public class TripMember {

    private Long tripId;
    private Long mno;
    private TripRole role;
    private LocalDateTime joinedAt;

    public static TripMember of(Long tripId, Long mno, TripRole role) {
        TripMember member = new TripMember();
        member.setTripId(tripId);
        member.setMno(mno);
        member.setRole(role);
        return member;
    }

    public boolean isOwner() {
        return role == TripRole.OWNER;
    }
}
