package com.ssafy.tastesync.model.service.ai.dto;

import java.util.List;

/**
 * AI 에 보내는 객체 (설계 그림 3-22, AI 전송용). 후보 정보, 참여자별 관심 분야, 지역 정보, 출발지 이름만 가진다.
 * 이름·이메일 필드는 두지 않는다 (명세 F08 3번, 설계 3.12).
 *
 * @param regions   후보 지역 목록 (A, B 와 후보 수). 대안 1은 A, 대안 2는 B 후보만 쓴다. 지역을 나누지 않았으면 빈 목록
 * @param startName 출발지 이름. 후보가 모두 출발지 근처일 때만 있고, 추천 이유 문장에만 쓴다. 좌표는 보내지 않는다
 */
public record AiPlanInput(List<Candidate> candidates, List<AnonymousPreference> preferences, List<Region> regions,
                          String startName) {

    public AiPlanInput(List<Candidate> candidates, List<AnonymousPreference> preferences) {
        this(candidates, preferences, List.of(), null);
    }

    public AiPlanInput(List<Candidate> candidates, List<AnonymousPreference> preferences, List<Region> regions) {
        this(candidates, preferences, regions, null);
    }
}
