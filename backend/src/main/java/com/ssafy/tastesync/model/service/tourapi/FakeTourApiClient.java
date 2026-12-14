package com.ssafy.tastesync.model.service.tourapi;

import org.springframework.stereotype.Component;

/**
 * 관광공사 API 를 부르지 않는 가짜 TourApiClient (구현·운영 산출물 프로필 표의 "가짜 TourApiClient").
 * 항상 "소개 없음"을 돌려준다. F14 에서 KtoTourApiClient 를 만들면 키 유무로 둘 중 하나만 빈으로 등록한다.
 */
@Component
public class FakeTourApiClient implements TourApiClient {

    @Override
    public String fetchOverview(Integer contentId) {
        return null;
    }
}
