package com.ssafy.tastesync.model.service.tourapi;

import java.util.List;

/**
 * 동기화 목록 한 페이지 (설계 그림 3-18).
 *
 * @param items      이 페이지에서 modifiedSince 이후에 바뀐 관광지
 * @param pageNo     1부터
 * @param totalCount 조건에 맞는 전체 건수 (modifiedSince 와 관계없는 수)
 * @param hasMore    다음 페이지를 더 받아야 하는지. 수정 시각 내림차순이라 modifiedSince 이전 건이 나오면 false.
 *                   그림 3-18 에 없는 필드다 (7일차 안건 Q1)
 */
public record TourApiPage(List<TourApiItem> items, int pageNo, int totalCount, boolean hasMore) {

    public static TourApiPage empty(int pageNo) {
        return new TourApiPage(List.of(), pageNo, 0, false);
    }
}
