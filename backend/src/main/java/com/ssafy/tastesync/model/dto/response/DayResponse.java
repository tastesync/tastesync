package com.ssafy.tastesync.model.dto.response;

import java.time.LocalDate;
import java.util.List;

/**
 * 일차 하나의 일정. 여행 상세와 모든 일정 편집 응답이 같은 모양을 쓴다. (DayResponseAssembler 가 만든다)
 *
 * @param totalCost      비용을 아는 항목만 더한 1인 기준 합계(원)
 * @param hasUnknownCost 비용이 비어 있는 항목이 하나라도 있으면 true
 * @param validation     B 의 일정 검진 결과. issues[].itemOrder 는 items[].sortOrder 와 같은 값이고,
 *                       하루 전체 문제(DAY_TOO_LONG)는 itemOrder 가 null 이다.
 * @param travelMinutes  items 와 같은 순서. 앞 장소에서 오는 자동차 이동 시간(분, 검진과 같은 값).
 *                       첫 항목·좌표 없는 구간은 null
 */
public record DayResponse(Long dayId, Integer dayNo, LocalDate date, List<ItemResponse> items,
                          int totalCost, boolean hasUnknownCost, ValidationResult validation,
                          List<Integer> travelMinutes) {
}
