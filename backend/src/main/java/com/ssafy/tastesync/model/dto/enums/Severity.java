package com.ssafy.tastesync.model.dto.enums;

/**
 * 검진 문제의 심각도. (F09, 설계 그림 3-24)
 * ERROR 가 있는 대안은 방장 확정에서 막히고(I004), WARNING 은 표시만 한다.
 */
public enum Severity {
    WARNING,
    ERROR
}
