package com.ssafy.tastesync.model.dto.response;

import java.math.BigDecimal;

import com.ssafy.tastesync.model.dto.Attraction;

/**
 * 일정 항목을 저장할 때 쓰는 관광지 기준 정보. (B 제공, A 의 일정 편집이 사용)
 * 화면이 보낸 장소명·주소·좌표를 믿지 않고 이 값으로 채운다.
 * 필드는 설계 그림 3-16 에 개발사이클 "A·B 연동 지점"의 체류 시간을 더했다. 체류 시간과 비용은 시범 지역 밖이면 null 이다.
 * 비용은 A 일정 항목(ScheduleItem.cost)과 같은 Integer 로 둔다. (그림 3-16 은 Long, 3일차 회의에서 결정)
 * 바꾸기 전에 A 에게 먼저 알린다.
 */
public record AttractionReference(
        Long attractionNo,
        String placeName,
        String address,
        BigDecimal latitude,
        BigDecimal longitude,
        Integer defaultStayMinutes,
        Integer estimatedCost) {

    public static AttractionReference from(Attraction a) {
        return new AttractionReference(a.getAttractionNo(), a.getTitle(), a.getAddress(), a.getLatitude(),
                a.getLongitude(), a.getDefaultStayMinutes(), a.getEstimatedCost());
    }
}
