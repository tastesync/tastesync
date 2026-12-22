package com.ssafy.tastesync.model.dto.response;

import java.util.List;
import java.util.Map;

import com.ssafy.tastesync.model.dto.enums.InterestTag;

/**
 * AI 대안 하나의 응답 (설계 그림 3-22). 저장하지 않는다.
 *
 * @param items          대안 항목. itemId 는 null, sortOrder 는 1부터. 장소명·주소·좌표·비용은 DB 값
 * @param totalCost      비용이 있는 항목의 1인 비용 합계(원). 그림 3-22 는 Long 이지만 A 의 DayResponse.totalCost(int)에
 *                       맞췄다 (5일차 안건 N1)
 * @param hasUnknownCost 비용이 없는 항목이 하나라도 있으면 true
 * @param validation     이 대안의 검진 결과
 * @param itemTags       항목 관광지 번호 → 관심 분야 태그. 화면명세서 S05-a "09:30 · 자연" 표시용.
 *                       그림 3-22 에 없는 필드로, 화면명세서 우선에 따라 더했다 (6일차 안건 P7, 사용자 승인 12-16)
 * @param travelMinutes  items 와 같은 순서. 앞 장소에서 오는 자동차 이동 시간(분). 좌표 없는 구간은 null.
 *                       첫 항목은 출발지에서 오는 시간이고, 출발지를 쓰지 않았으면 null
 */
public record PlanOption(
        String title,
        String reason,
        List<ScheduleItem> items,
        int totalCost,
        boolean hasUnknownCost,
        ValidationResult validation,
        Map<Long, List<InterestTag>> itemTags,
        List<Integer> travelMinutes) {
}
