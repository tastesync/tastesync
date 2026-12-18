package com.ssafy.tastesync.model.dto.response;

import java.math.BigDecimal;
import java.time.LocalTime;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.ssafy.tastesync.model.dto.TripItem;

/**
 * 공개용 일정의 장소. 메모와 비용은 넣지 않는다.
 */
public record SnapshotPlace(String placeName, String address, BigDecimal latitude, BigDecimal longitude,
                            Integer sortOrder, @JsonFormat(pattern = "HH:mm") LocalTime visitTime) {

    public static SnapshotPlace from(TripItem item) {
        return new SnapshotPlace(item.getPlaceName(), item.getAddress(), item.getLatitude(), item.getLongitude(),
                item.getSortOrder(), item.getVisitTime());
    }
}
