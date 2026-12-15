package com.ssafy.tastesync.model.dto.enums;

/**
 * 하루 일정 검진의 요약 상태. (F09, 설계 그림 3-24)
 * ERROR 가 하나라도 있으면 HAS_ERRORS, WARNING 만 있으면 HAS_WARNINGS, 문제가 없으면 PASS 다.
 */
public enum ValidationStatus {
    PASS,
    HAS_WARNINGS,
    HAS_ERRORS
}
