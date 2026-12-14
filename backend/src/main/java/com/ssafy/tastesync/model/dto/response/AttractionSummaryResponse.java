package com.ssafy.tastesync.model.dto.response;

import java.math.BigDecimal;

import com.ssafy.tastesync.model.dto.Attraction;

/**
 * 관광지 검색 목록 한 줄 (설계 그림 3-16). 대표 이미지는 관광공사 서버 URL 이다.
 */
public record AttractionSummaryResponse(
        Long attractionNo,
        String title,
        String address,
        BigDecimal latitude,
        BigDecimal longitude,
        String firstImage1) {

    public static AttractionSummaryResponse from(Attraction a) {
        return new AttractionSummaryResponse(a.getAttractionNo(), a.getTitle(), a.getAddress(), a.getLatitude(),
                a.getLongitude(), a.getFirstImage1());
    }
}
