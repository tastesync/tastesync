package com.ssafy.tastesync.model.dto.response;

import java.math.BigDecimal;
import java.util.List;

import com.ssafy.tastesync.model.dto.Attraction;
import com.ssafy.tastesync.model.dto.enums.InterestTag;

/**
 * 관광지 상세 (설계 그림 3-16). 시범 지역(제주) 밖이면 기본 체류 시간과 추정 비용이 null 이다.
 * 자동 분류된 태그는 있을 수 있다. 소개는 없을 수 있다. 화면은 상세 아래에 "출처: 한국관광공사"를 표시한다.
 */
public record AttractionDetailResponse(
        Long attractionNo,
        String title,
        String address,
        BigDecimal latitude,
        BigDecimal longitude,
        String firstImage1,
        String overview,
        List<InterestTag> interestTags,
        Integer defaultStayMinutes,
        Long estimatedCost) {

    public static AttractionDetailResponse from(Attraction a) {
        return new AttractionDetailResponse(a.getAttractionNo(), a.getTitle(), a.getAddress(), a.getLatitude(),
                a.getLongitude(), a.getFirstImage1(), a.getOverview(), InterestTag.fromCsv(a.getInterestTags()),
                a.getDefaultStayMinutes(), a.getEstimatedCost() == null ? null : a.getEstimatedCost().longValue());
    }
}
