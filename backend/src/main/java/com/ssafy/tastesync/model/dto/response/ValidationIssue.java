package com.ssafy.tastesync.model.dto.response;

import com.ssafy.tastesync.model.dto.enums.RuleCode;
import com.ssafy.tastesync.model.dto.enums.Severity;

/**
 * 검진 문제 하나. (B 제공 값 객체, 설계 그림 3-24)
 *
 * @param ruleCode  규칙 코드
 * @param severity  심각도
 * @param itemOrder 문제가 있는 항목의 순서. ScheduleItem.sortOrder 와 같다 (AI 대안에는 itemId 가 없어서 순서로 가리킨다).
 *                  하루 전체의 문제(DAY_TOO_LONG)는 null 이다.
 * @param message   화면에 보여 줄 이유 문장
 */
public record ValidationIssue(RuleCode ruleCode, Severity severity, Integer itemOrder, String message) {
}
