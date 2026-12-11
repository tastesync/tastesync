package com.ssafy.tastesync.model.dto;

import java.time.LocalDateTime;

import com.ssafy.tastesync.model.dto.enums.TripRole;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 여행 상세의 참여자 한 명. trip_members 에 회원 이름을 붙인 조인 결과.
 */
@Getter
@Setter
@NoArgsConstructor
public class TripMemberRow {

    private Long mno;
    private String name;
    private TripRole role;
    private LocalDateTime joinedAt;
}
