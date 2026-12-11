package com.ssafy.tastesync.model.dto.response;

import java.time.LocalDate;
import java.util.List;

/**
 * 일차 하나의 일정. 여행 상세와 모든 일정 편집 응답이 같은 모양을 쓴다. (DayResponseAssembler 가 만든다)
 *
 * @param totalCost      비용을 아는 항목만 더한 1인 기준 합계(원)
 * @param hasUnknownCost 비용이 비어 있는 항목이 하나라도 있으면 true
 */
// TODO(4일차 연동): B 의 ValidationResult 가 정해지면 validation 필드를 붙인다.
public record DayResponse(Long dayId, Integer dayNo, LocalDate date, List<ItemResponse> items,
                          int totalCost, boolean hasUnknownCost) {
}
