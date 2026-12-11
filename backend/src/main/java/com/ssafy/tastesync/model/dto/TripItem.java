package com.ssafy.tastesync.model.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.LocalTime;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * trip_items 테이블. 좌표, 방문 시각, 체류 시간, 비용은 비어 있을 수 있다.
 * 비용은 1인 기준이고, null 이면 미상이다.
 */
@Getter
@Setter
@NoArgsConstructor
public class TripItem {

    private Long itemId;
    private Long dayId;
    private Long attractionNo;
    private String kakaoPlaceId;
    private String placeName;
    private String address;
    private BigDecimal latitude;
    private BigDecimal longitude;
    private LocalTime visitTime;
    private Integer stayMinutes;
    private Integer cost;
    private String memo;
    private Integer sortOrder;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
