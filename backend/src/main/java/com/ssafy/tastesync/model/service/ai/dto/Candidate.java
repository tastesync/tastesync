package com.ssafy.tastesync.model.service.ai.dto;

import java.math.BigDecimal;
import java.util.List;

import com.ssafy.tastesync.model.dto.Attraction;
import com.ssafy.tastesync.model.dto.enums.InterestTag;

/**
 * AI 에 보내는 후보 장소 한 곳 (설계 그림 3-22, AI 전송용). 이름 외에 사람을 알 수 있는 정보는 없다.
 *
 * @param stayMinutes 관광지 기본 체류 시간(분)
 * @param cost        1인 추정 비용(원). 일정 항목·관광지와 같은 Integer (3일차 결정 K)
 * @param region      좌표로 묶은 권역 이름 (R1~R4, 서→동). AI 가 가까운 장소끼리 고르게 쓴다. 정하기 전이면 null
 */
public record Candidate(
        Long attractionNo,
        String title,
        List<InterestTag> interestTags,
        Integer stayMinutes,
        Integer cost,
        BigDecimal latitude,
        BigDecimal longitude,
        String region) {

    /** 권역을 정하기 전 후보. */
    public Candidate(Long attractionNo, String title, List<InterestTag> interestTags, Integer stayMinutes,
                     Integer cost, BigDecimal latitude, BigDecimal longitude) {
        this(attractionNo, title, interestTags, stayMinutes, cost, latitude, longitude, null);
    }

    public Candidate withRegion(String newRegion) {
        return new Candidate(attractionNo, title, interestTags, stayMinutes, cost, latitude, longitude, newRegion);
    }

    public static Candidate from(Attraction attraction) {
        return new Candidate(attraction.getAttractionNo(), attraction.getTitle(),
                InterestTag.fromCsv(attraction.getInterestTags()), attraction.getDefaultStayMinutes(),
                attraction.getEstimatedCost(), attraction.getLatitude(), attraction.getLongitude());
    }
}
