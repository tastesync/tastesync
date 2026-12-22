package com.ssafy.tastesync.model.service.ai.dto;

/**
 * 후보 지역 하나 (AI 전송용). CandidateSelector 가 반경으로 묶은 지역이다. 대안 1은 A, 대안 2는 B 의 후보만 쓴다.
 *
 * @param name  A 또는 B
 * @param count 이 지역의 후보 수
 */
public record Region(String name, int count) {
}
