package com.ssafy.tastesync.model.service;

import com.ssafy.tastesync.model.dto.request.AiPlanStart;
import com.ssafy.tastesync.model.dto.response.AiPlanResponse;

/**
 * AI 대안 (설계 그림 3-21, 명세 F08). 방장 확정 apply 는 6일차 PlanApplyService 가 맡는다.
 */
public interface AiPlanService {

    /**
     * 고른 일차의 하루 일정 대안 2개를 만든다. 저장하지 않는다.
     * 출발지(start)가 있으면 그 근처에서 후보를 고르고 첫 장소까지의 이동 시간을 넣는다. null 이면 출발지 없이 만든다.
     *
     * @throws com.ssafy.tastesync.common.BusinessException 방장 아님 A004, 다른 여행의 일차 T002, 한도 초과 I005,
     *                                                      후보 부족 I006, 형식 오류 I002, 시간 초과 I003, 공급자 오류 I001
     */
    AiPlanResponse create(Long mno, Long tripId, Long dayId, AiPlanStart start);

    /** 출발지 없이 만든다. */
    default AiPlanResponse create(Long mno, Long tripId, Long dayId) {
        return create(mno, tripId, dayId, null);
    }
}
