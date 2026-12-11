package com.ssafy.tastesync.model.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * trips 테이블. mno 는 만든 사람 기록이고, 권한은 trip_members 로만 판단한다.
 * version 은 일정이 바뀔 때만 TripVersionService.advance 로 올린다.
 */
@Getter
@Setter
@NoArgsConstructor
public class Trip {

    private Long tripId;
    private Long mno;
    private String title;
    private LocalDate startDate;
    private LocalDate endDate;
    private Integer sidoCode;
    private Integer budget;
    private Long version;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public static Trip newTrip(Long mno, String title, LocalDate startDate, LocalDate endDate,
                               Integer sidoCode, Integer budget) {
        Trip trip = new Trip();
        trip.setMno(mno);
        trip.setTitle(title);
        trip.setStartDate(startDate);
        trip.setEndDate(endDate);
        trip.setSidoCode(sidoCode);
        trip.setBudget(budget);
        trip.setVersion(0L);
        return trip;
    }
}
