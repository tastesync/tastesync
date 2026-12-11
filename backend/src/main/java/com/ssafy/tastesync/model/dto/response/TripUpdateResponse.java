package com.ssafy.tastesync.model.dto.response;

/**
 * 여행 정보 수정 결과. 화면은 version 을 이 값으로 바꿔 보관한다.
 */
public record TripUpdateResponse(Long tripId, String title, Integer budget, Long version) {
}
