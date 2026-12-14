package com.ssafy.tastesync.model.dto;

import java.time.LocalDateTime;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * trip_preferences 테이블. 여행 참여자 한 명의 관심 분야 1~3개.
 */
@Getter
@Setter
@NoArgsConstructor
public class TripPreference {

    private Long tripId;
    private Long mno;
    /** 쉼표로 이은 InterestTag 이름. */
    private String interestTags;
    private LocalDateTime updatedAt;

    public static TripPreference of(Long tripId, Long mno, String interestTags) {
        TripPreference preference = new TripPreference();
        preference.setTripId(tripId);
        preference.setMno(mno);
        preference.setInterestTags(interestTags);
        return preference;
    }
}
