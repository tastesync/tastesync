package com.ssafy.tastesync.model.dto.response;

import java.util.List;

/**
 * AI 대안 생성 응답 (설계 그림 3-22). 저장하지 않는다.
 *
 * @param baseVersion 대안을 만들 때의 여행 version. 방장 확정(6일차) 요청의 expectedVersion 으로 쓴다
 * @param plans       대안 2개
 */
public record AiPlanResponse(Long baseVersion, List<PlanOption> plans) {
}
