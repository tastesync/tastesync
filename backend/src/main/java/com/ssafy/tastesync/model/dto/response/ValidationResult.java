package com.ssafy.tastesync.model.dto.response;

import java.util.List;

import com.ssafy.tastesync.model.dto.enums.ValidationStatus;

/**
 * 하루 일정 검진 결과. A·B 가 함께 쓰는 값 객체다. (B 제공, 설계 그림 3-24, 컨벤션 1절)
 * A 의 여행 상세·일정 편집 응답(DayResponse), B 의 AI 대안·방장 확정이 쓴다. 필드를 바꾸기 전에 A 에게 먼저 알린다.
 *
 * @param status 요약 상태
 * @param issues 문제 목록. 문제가 없으면 빈 목록이다.
 */
public record ValidationResult(ValidationStatus status, List<ValidationIssue> issues) {
}
