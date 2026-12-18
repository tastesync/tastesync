package com.ssafy.tastesync.model.service;

import com.ssafy.tastesync.model.dto.request.PlanApplyRequest;
import com.ssafy.tastesync.model.dto.response.ScheduleChangeResponse;

/**
 * 방장 확정 (설계 그림 3-21, 명세 F11). 고른 AI 대안으로 한 일차의 일정을 바꾼다.
 */
public interface PlanApplyService {

    /**
     * 장소 정보를 DB 에서 다시 채우고 재검진한 뒤, version 을 올리고 그 일차의 항목을 바꾼다.
     *
     * @return 새 version 과 바뀐 일차 1개
     * @throws com.ssafy.tastesync.common.BusinessException 방장 아님 A004, 다른 여행의 일차 T002, 없는 관광지 G001,
     *                                                      검진 ERROR I004(body 에 검진 결과), version 다름 T007
     */
    ScheduleChangeResponse apply(Long mno, Long tripId, Long dayId, PlanApplyRequest request);
}
