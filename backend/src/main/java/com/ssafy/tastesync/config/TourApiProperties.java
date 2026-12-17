package com.ssafy.tastesync.config;

import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 한국관광공사 국문 관광정보(KorService2) 설정 (설계 그림 3-17, 구현·운영 2.4). B 담당, F14.
 *
 * @param baseUrl            https://apis.data.go.kr/B551011/KorService2
 * @param serviceKey         .env 의 TOUR_API_KEY. 비어 있으면 FakeTourApiClient 를 쓴다. 로그·응답에 남기지 않는다
 * @param mobileApp          MobileApp 파라미터. tastesync
 * @param numOfRows          한 페이지 건수. 100 (페이지마다 따로 커밋한다)
 * @param timeoutSeconds     호출 제한 시간. 5초. 넘으면 G003
 * @param scheduledSidoCodes 매일 04:00 에 동기화할 시도. .env 의 TOUR_SCHEDULED_SIDO_CODES, 기본 39(제주)
 */
@ConfigurationProperties(prefix = "tour-api")
public record TourApiProperties(
        String baseUrl,
        String serviceKey,
        String mobileApp,
        int numOfRows,
        int timeoutSeconds,
        List<Integer> scheduledSidoCodes) {

    public boolean hasServiceKey() {
        return serviceKey != null && !serviceKey.isBlank();
    }
}
