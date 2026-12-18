package com.ssafy.tastesync.model.service.tourapi;

import java.time.LocalDateTime;

import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.stereotype.Component;

/**
 * 관광공사 API 를 부르지 않는 가짜 TourApiClient (구현·운영 6.3 테스트 환경의 "가짜 TourApiClient").
 * TOUR_API_KEY 가 비어 있을 때만 뜬다. 소개는 항상 없고, 동기화 목록은 항상 빈 페이지다.
 */
@Component
@ConditionalOnExpression("'${tour-api.service-key:}' == ''")
public class FakeTourApiClient implements TourApiClient {

    @Override
    public TourApiPage fetchSyncList(Integer areaCode, LocalDateTime modifiedSince, int pageNo) {
        return TourApiPage.empty(pageNo);
    }

    @Override
    public String fetchOverview(Integer contentId) {
        return null;
    }
}
