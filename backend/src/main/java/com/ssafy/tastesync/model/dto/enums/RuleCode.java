package com.ssafy.tastesync.model.dto.enums;

/**
 * 검진 규칙 코드. (F09, 설계 그림 3-24, 명세 "검진 규칙과 화면 표시")
 * <ul>
 *   <li>TIME_MISSING (WARNING): 방문 시각이나 체류 시간이 비어 있다</li>
 *   <li>TIME_OVERLAP (ERROR): 앞 일정이 끝나기 전에 다음 일정이 시작된다</li>
 *   <li>TRAVEL_TOO_SHORT (ERROR): 직선거리를 평균 속도로 나눈 이동 시간보다 간격이 짧다</li>
 *   <li>DAY_TOO_LONG (WARNING): 하루 체류 시간 합이 상한을 넘는다</li>
 * </ul>
 */
public enum RuleCode {
    TIME_MISSING,
    TIME_OVERLAP,
    TRAVEL_TOO_SHORT,
    DAY_TOO_LONG
}
