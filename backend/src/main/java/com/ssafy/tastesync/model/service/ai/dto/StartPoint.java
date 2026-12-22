package com.ssafy.tastesync.model.service.ai.dto;

import java.math.BigDecimal;

/**
 * 후보 선정의 기준이 되는 출발지 (내부 전달용). service/ai 가 요청 DTO 를 직접 보지 않도록 따로 둔다.
 *
 * @param name      출발지 이름. AI 에는 이름만 보낸다
 * @param latitude  위도
 * @param longitude 경도
 */
public record StartPoint(String name, BigDecimal latitude, BigDecimal longitude) {
}
