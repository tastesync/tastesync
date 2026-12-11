package com.ssafy.tastesync.model.dto.response;

import java.math.BigDecimal;
import java.time.LocalTime;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.ssafy.tastesync.model.dto.TripItem;

/**
 * 일정 항목 하나. 방문 시각은 "HH:mm", 비용은 1인 기준(원)이다.
 */
public record ItemResponse(
        Long itemId,
        Long dayId,
        Integer sortOrder,
        Long attractionNo,
        String kakaoPlaceId,
        String placeName,
        String address,
        BigDecimal latitude,
        BigDecimal longitude,
        @JsonFormat(pattern = "HH:mm") LocalTime visitTime,
        Integer stayMinutes,
        Integer cost,
        String memo) {

    public static ItemResponse from(TripItem item) {
        return new ItemResponse(item.getItemId(), item.getDayId(), item.getSortOrder(), item.getAttractionNo(),
                item.getKakaoPlaceId(), item.getPlaceName(), item.getAddress(), item.getLatitude(),
                item.getLongitude(), item.getVisitTime(), item.getStayMinutes(), item.getCost(), item.getMemo());
    }
}
