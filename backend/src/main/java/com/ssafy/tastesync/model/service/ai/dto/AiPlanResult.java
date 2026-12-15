package com.ssafy.tastesync.model.service.ai.dto;

import java.util.List;

/**
 * AI 에서 받는 객체 (설계 그림 3-22, AI 수신용). 대안 2개.
 */
public record AiPlanResult(List<AiOption> options) {
}
