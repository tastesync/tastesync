package com.ssafy.tastesync.model.service.ai.dto;

import java.util.List;

/**
 * 후보 선정 결과 (설계 그림 3-22, 내부 전달용). BasicAiPlanService 가 AiPlanInput 을 만들 때 쓴다.
 *
 * @param candidates  지역 A 후보 다음에 지역 B 후보 (합쳐서 최대 candidateLimit 곳). 지역 안에서는 고른 순서
 * @param preferences 선호를 입력한 참여자들의 관심 분야. 아무도 입력하지 않았으면 기본 선호 하나 (회의 M6)
 * @param regions     후보 지역 (A, B). 두 지역을 만들지 못했거나 출발지 근처에서 골랐으면 빈 목록이고, 후보의 region 도 null
 * @param startApplied 출발지 근처에서 골랐으면 true
 */
public record CandidateSet(List<Candidate> candidates, List<AnonymousPreference> preferences, List<Region> regions,
                           boolean startApplied) {

    /** 지역을 나누지 않은 결과. */
    public CandidateSet(List<Candidate> candidates, List<AnonymousPreference> preferences) {
        this(candidates, preferences, List.of(), false);
    }

    /** 출발지 없이 지역 A·B 로 나눈 결과. */
    public CandidateSet(List<Candidate> candidates, List<AnonymousPreference> preferences, List<Region> regions) {
        this(candidates, preferences, regions, false);
    }
}
