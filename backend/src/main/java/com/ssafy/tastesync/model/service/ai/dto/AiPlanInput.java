package com.ssafy.tastesync.model.service.ai.dto;

import java.util.List;

/**
 * AI 에 보내는 객체 (설계 그림 3-22, AI 전송용). 후보 정보와 참여자별 관심 분야만 가진다.
 * 이름·이메일 필드는 두지 않는다 (명세 F08 3번, 설계 3.12).
 */
public record AiPlanInput(List<Candidate> candidates, List<AnonymousPreference> preferences) {

    public static AiPlanInput from(CandidateSet set) {
        return new AiPlanInput(set.candidates(), set.preferences());
    }
}
