package com.ssafy.tastesync.model.service.tourapi;

/**
 * 한국관광공사 국문 관광정보(KorService2) 호출 (설계 그림 3-17, B 담당).
 * 3일차는 소개 글(fetchOverview)만 쓴다. 동기화 목록(fetchSyncList)과 KtoTourApiClient 는 F14(7일차)에서 더한다.
 */
public interface TourApiClient {

    /**
     * 공통정보 API 에서 관광지 소개를 받는다. 5초 제한.
     * @return 소개. 없으면 null
     */
    String fetchOverview(Integer contentId);
}
