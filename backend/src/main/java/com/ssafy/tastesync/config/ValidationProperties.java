package com.ssafy.tastesync.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 일정 검진 설정. (B 담당)
 *
 * @param averageSpeedKmh   이동 시간 계산에 쓰는 평균 속도. 기본 30
 * @param maxDailyStayHours 하루 체류 시간 합의 상한. 기본 12
 */
@ConfigurationProperties(prefix = "validation")
public record ValidationProperties(int averageSpeedKmh, int maxDailyStayHours) {
}
