package com.ssafy.tastesync.model.dto;

import java.time.LocalDate;

import com.ssafy.tastesync.model.dto.enums.TripRole;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 내 여행 목록 한 줄. trips, sidos, trip_members 조인 결과.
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
}
