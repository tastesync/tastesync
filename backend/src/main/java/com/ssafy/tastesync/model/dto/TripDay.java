package com.ssafy.tastesync.model.dto;

import java.time.LocalDate;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * trip_days 테이블. 여행을 만들 때 기간만큼 만들고, 기간은 바꿀 수 없으므로 date 도 그대로 둔다.
 */
@Getter
@Setter
@NoArgsConstructor
public class TripDay {

    private Long dayId;
    private Long tripId;
    private Integer dayNo;
    private LocalDate date;

    public static TripDay of(Long tripId, int dayNo, LocalDate date) {
        TripDay day = new TripDay();
        day.setTripId(tripId);
        day.setDayNo(dayNo);
        day.setDate(date);
        return day;
    }
}
