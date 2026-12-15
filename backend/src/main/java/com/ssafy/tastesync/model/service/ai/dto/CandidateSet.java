package com.ssafy.tastesync.model.service.ai.dto;

import java.util.List;

/**
 * 후보 선정 결과 (설계 그림 3-22, 내부 전달용). BasicAiPlanService 가 AiPlanInput 을 만들 때 쓴다.
 *
 * @param candidates  점수 순 후보 (최대 candidateLimit 곳)
 * @param preferences 선호를 입력한 참여자들의 관심 분야. 아무도 입력하지 않았으면 기본 선호 하나 (회의 M6)
 */
public record CandidateSet(List<Candidate> candidates, List<AnonymousPreference> preferences) {
}
