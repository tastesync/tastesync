package com.ssafy.tastesync.model.service.ai;

import com.ssafy.tastesync.model.service.ai.dto.AiPlanInput;
import com.ssafy.tastesync.model.service.ai.dto.AiPlanResult;

/**
 * 외부 AI 호출 (설계 그림 3-21). 구현은 키가 있으면 ExternalAiGateway, 비어 있으면 FakeAiGateway 하나만 뜬다.
 */
public interface AiGateway {

    /**
     * 대안 2개를 받는다.
     *
     * @throws com.ssafy.tastesync.common.BusinessException 시간 초과 I003, 공급자 오류 I001, 응답 형식 오류 I002
     */
    AiPlanResult generate(AiPlanInput input);
}
