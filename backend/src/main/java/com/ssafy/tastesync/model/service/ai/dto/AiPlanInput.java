package com.ssafy.tastesync.model.service.ai.dto;

import java.util.List;

/**
 * AI 에 보내는 객체 (설계 그림 3-22, AI 전송용). 후보 정보, 참여자별 관심 분야, 지역 정보만 가진다.
 * 이름·이메일 필드는 두지 않는다 (명세 F08 3번, 설계 3.12).
 *
 * @param regions 후보 지역 목록 (A, B 와 후보 수). 대안 1은 A, 대안 2는 B 후보만 쓴다. 지역을 나누지 않았으면 빈 목록
 */
public record AiPlanInput(List<Candidate> candidates, List<AnonymousPreference> preferences, List<Region> regions) {

    public AiPlanInput(List<Candidate> candidates, List<AnonymousPreference> preferences) {
        this(candidates, preferences, List.of());
    }
}
