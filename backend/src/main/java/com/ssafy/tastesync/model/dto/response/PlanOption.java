package com.ssafy.tastesync.model.dto.response;

import java.util.List;

/**
 * AI 대안 하나의 응답 (설계 그림 3-22). 저장하지 않는다.
 *
 * @param items          대안 항목. itemId 는 null, sortOrder 는 1부터. 장소명·주소·좌표·비용은 DB 값
 * @param totalCost      비용이 있는 항목의 1인 비용 합계(원). 그림 3-22 는 Long 이지만 A 의 DayResponse.totalCost(int)에
 *                       맞췄다 (5일차 안건 N1)
 * @param hasUnknownCost 비용이 없는 항목이 하나라도 있으면 true
 * @param validation     이 대안의 검진 결과
 */
public record PlanOption(
        String title,
        String reason,
        List<ScheduleItem> items,
        int totalCost,
        boolean hasUnknownCost,
        ValidationResult validation) {
}
