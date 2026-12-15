package com.ssafy.tastesync.model.service.ai.dto;

import java.util.List;

/**
 * AI 대안 하나 (설계 그림 3-22, AI 수신용). 하루 일정 전체이며 장소는 4~6곳이다.
 */
public record AiOption(String title, String reason, List<AiItem> items) {
}
