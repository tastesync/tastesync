package com.ssafy.tastesync.model.service.tourapi;

import java.time.LocalDateTime;

/**
 * 한국관광공사 국문 관광정보(KorService2) 호출 (설계 그림 3-17, B 담당).
 * 키가 있으면 KtoTourApiClient, 없으면 FakeTourApiClient 가 빈으로 뜬다.
 */
public interface TourApiClient {

    /**
     * 동기화 목록 API 한 페이지. 수정 시각 내림차순으로 받는다. 5초 제한, 실패는 G003.
     *
     * @param areaCode      시도 코드 (sidos.sido_code)
     * @param modifiedSince 이 시각 이후 바뀐 것만. null 이면 전부
     * @param pageNo        1부터
     */
    TourApiPage fetchSyncList(Integer areaCode, LocalDateTime modifiedSince, int pageNo);

    /**
     * 공통정보 API 에서 관광지 소개를 받는다. 5초 제한.
     * @return 소개. 없으면 null
     */
    String fetchOverview(Integer contentId);
}
