package com.ssafy.tastesync.model.service.validation;

import java.util.List;

import com.ssafy.tastesync.model.dto.response.ScheduleItem;
import com.ssafy.tastesync.model.dto.response.ValidationIssue;

/**
 * 검진 규칙 하나. (설계 그림 3-23) 구현은 @Component 로 등록하면 BasicValidationService 가 모두 실행한다.
 */
public interface ValidationRule {

    /**
     * @param items 한 일차의 항목 (일차 안 순서대로)
     * @return 찾은 문제. 없으면 빈 목록
     */
    List<ValidationIssue> check(List<ScheduleItem> items);
}
