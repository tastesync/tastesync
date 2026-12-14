package com.ssafy.tastesync.model.dto.response;

import java.util.List;

/**
 * 일정 편집 응답. 화면은 version 을 바꿔 보관하고, days 의 일차만 바꿔 그린다.
 *
 * @param version 올라간 새 version
 * @param days    바뀐 일차. 보통 1개이고, 항목을 다른 일차로 옮기면 2개(day_no 순)
 */
public record ScheduleChangeResponse(long version, List<DayResponse> days) {
}
