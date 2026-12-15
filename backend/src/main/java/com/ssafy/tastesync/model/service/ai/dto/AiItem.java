package com.ssafy.tastesync.model.service.ai.dto;

/**
 * AI 대안의 장소 하나 (설계 그림 3-22, AI 수신용).
 * 장소명·주소·좌표·비용은 받지 않는다. 서버가 DB 값으로 채운다 (명세 F08 5번).
 *
 * @param visitTime   "HH:mm". 서버가 형식을 확인한 뒤 LocalTime 으로 바꾼다
 * @param stayMinutes 체류 시간(분). 없거나 0 이하면 형식 오류 (5일차 안건 N5)
 */
public record AiItem(Long attractionNo, String visitTime, Integer stayMinutes) {
}
