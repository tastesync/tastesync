package com.ssafy.tastesync.model.dto.response;

import java.util.List;

/**
 * AI 대안 생성 응답 (설계 그림 3-22). 저장하지 않는다.
 *
 * @param baseVersion 대안을 만들 때의 여행 version. 방장 확정(6일차) 요청의 expectedVersion 으로 쓴다
 * @param plans       대안 2개
 * @param startApplied 출발지를 보냈고 그 근처에서 후보를 골랐으면 true. 출발지 근처에 장소가 모자라 출발지 없이
 *                     골랐거나 출발지를 보내지 않았으면 false
 */
public record AiPlanResponse(Long baseVersion, List<PlanOption> plans, boolean startApplied) {
}
