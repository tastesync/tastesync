package com.ssafy.tastesync.model.service;

import com.ssafy.tastesync.model.dto.response.AiPlanResponse;

/**
 * AI 대안 (설계 그림 3-21, 명세 F08). 방장 확정 apply 는 6일차 PlanApplyService 가 맡는다.
 */
public interface AiPlanService {

    /**
     * 고른 일차의 하루 일정 대안 2개를 만든다. 저장하지 않는다.
     *
     * @throws com.ssafy.tastesync.common.BusinessException 방장 아님 A004, 다른 여행의 일차 T002, 한도 초과 I005,
     *                                                      후보 부족 I006, 형식 오류 I002, 시간 초과 I003, 공급자 오류 I001
     */
    AiPlanResponse create(Long mno, Long tripId, Long dayId);
}
