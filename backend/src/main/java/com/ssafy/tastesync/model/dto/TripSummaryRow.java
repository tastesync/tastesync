package com.ssafy.tastesync.model.dto;

import java.time.LocalDate;

import com.ssafy.tastesync.model.dto.enums.TripRole;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 내 여행 목록 한 줄. trips, sidos, trip_members 조인 결과와 표지 사진.
 */
@Getter
@Setter
@NoArgsConstructor
public class TripSummaryRow {

    private Long tripId;
    private String title;
    private LocalDate startDate;
    private LocalDate endDate;
    private String sidoName;
    private TripRole myRole;
    private Integer memberCount;
    /** 일정에 있는 관광지 사진 하나. 바다·자연이 먼저이고, 사진이 있는 관광지가 없으면 null. */
    private String coverImage;
}
