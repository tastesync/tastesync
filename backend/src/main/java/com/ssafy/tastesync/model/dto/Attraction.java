package com.ssafy.tastesync.model.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * attractions 테이블. 좌표, 체류 시간, 비용처럼 값이 없을 수 있는 필드는 wrapper 타입이다.
 * 체류 시간과 비용은 시범 지역(제주)만 값이 있다.
 */
@Getter
@Setter
@NoArgsConstructor
public class Attraction {

    private Long attractionNo;
    private Integer contentId;
    private String title;
    private Integer contentTypeId;
    private Integer sidoCode;
    private Integer gugunCode;
    private String address;
    private BigDecimal latitude;
    private BigDecimal longitude;
    private String firstImage1;
    private String overview;
    private String lclsSystm1;
    private String lclsSystm2;
    private String lclsSystm3;
    /** 쉼표로 이은 InterestTag 이름. */
    private String interestTags;
    /** MANUAL(시범 데이터) 또는 AUTO(분류 대응표). */
    private String tagSource;
    private Integer defaultStayMinutes;
    private Integer estimatedCost;
    private LocalDateTime syncedAt;
}
