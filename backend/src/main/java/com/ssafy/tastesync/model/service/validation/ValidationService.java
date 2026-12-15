package com.ssafy.tastesync.model.service.validation;

import java.util.List;

import com.ssafy.tastesync.model.dto.response.ScheduleItem;
import com.ssafy.tastesync.model.dto.response.ValidationResult;

/**
 * F09 일정 검진. 하루 일정 항목만 받아 계산하는 순수 로직이며 DB 에 접근하지 않는다. (B 제공, 설계 3.13·4.19)
 * A 의 DayResponseAssembler(여행 상세, 일정 편집), B 의 AI 대안과 방장 확정이 부른다.
 * 시그니처를 바꾸기 전에 A 에게 먼저 알린다.
 */
public interface ValidationService {

    /**
     * 하루 일정을 검진한다.
     *
     * @param items 한 일차의 항목. 일차 안 순서(sortOrder)대로 넘긴다. 빈 목록이면 PASS 다.
     */
    ValidationResult validateDay(List<ScheduleItem> items);
}
