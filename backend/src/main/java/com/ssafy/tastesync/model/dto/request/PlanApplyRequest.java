package com.ssafy.tastesync.model.dto.request;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/**
 * 방장 확정 요청 (설계 그림 3-22). expectedVersion 은 대안을 받을 때의 baseVersion 이다.
 * 항목은 AI 대안과 같은 4~6곳이고, 값이 빠지거나 개수가 다르면 C001 (6일차 안건 P1).
 */
public record PlanApplyRequest(
        @Schema(description = "대안을 받을 때의 기준 version (AiPlanResponse.baseVersion)", example = "3")
        @NotNull @PositiveOrZero Long expectedVersion,
        @Schema(description = "고른 대안의 항목. 방문 순서대로") @NotNull @Size(min = 4, max = 6)
        List<@NotNull @Valid PlanApplyItem> items,
        @Schema(description = "출발지. 있으면 그날 첫 항목으로 함께 저장한다. 대안에 출발지를 쓰지 않았으면 비운다")
        @Valid AiPlanStart start) {
}
