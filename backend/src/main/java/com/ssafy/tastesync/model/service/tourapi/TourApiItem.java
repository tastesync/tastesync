package com.ssafy.tastesync.model.service.tourapi;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 관광공사 동기화 목록(areaBasedSyncList2)의 관광지 한 건 (설계 그림 3-18). 응답의 문자열 값을 형으로 바꾼 것.
 * 빈 문자열은 null 이다. 좌표가 "0" 이면 null 이다.
 *
 * @param address      addr1 + " " + addr2
 * @param firstImage   응답의 firstimage. attractions.first_image1 에 넣는다
 * @param areaCode     응답의 areacode. 최근 등록 건은 비어 오는 경우가 많다 (7일차 안건 Q2)
 * @param showFlag     false(표출 중단)면 건너뛴다
 * @param modifiedTime 응답의 modifiedtime. 그림 3-18 에 없는 필드로, 마지막 성공 이후 바뀐 것만 고르는 데 쓴다 (7일차 안건 Q1)
 */
public record TourApiItem(
        Integer contentId,
        Integer contentTypeId,
        String title,
        String address,
        BigDecimal latitude,
        BigDecimal longitude,
        String firstImage,
        Integer areaCode,
        Integer sigunguCode,
        String lclsSystm1,
        String lclsSystm2,
        String lclsSystm3,
        boolean showFlag,
        LocalDateTime modifiedTime) {
}
