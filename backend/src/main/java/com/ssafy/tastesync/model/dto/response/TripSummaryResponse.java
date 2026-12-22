package com.ssafy.tastesync.model.dto.response;

import java.time.LocalDate;

import com.ssafy.tastesync.model.dto.TripSummaryRow;
import com.ssafy.tastesync.model.dto.enums.TripRole;

/**
 * 내 여행 목록 한 줄. coverImage 는 일정에 있는 관광지 사진 주소이고, 없으면 null.
 */
public record TripSummaryResponse(Long tripId, String title, LocalDate startDate, LocalDate endDate,
                                  String sidoName, TripRole myRole, Integer memberCount, String coverImage) {

    public static TripSummaryResponse from(TripSummaryRow row) {
        return new TripSummaryResponse(row.getTripId(), row.getTitle(), row.getStartDate(), row.getEndDate(),
                row.getSidoName(), row.getMyRole(), row.getMemberCount(), row.getCoverImage());
    }
}
