package com.ssafy.tastesync.model.dto.request;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

/**
 * 일차 안 순서 변경. 그 일차의 모든 항목 번호를 새 순서대로 보낸다.
 * 중복, 누락, 다른 일차의 번호가 있으면 T005 다. 빈 일차는 빈 목록을 보낸다.
 */
public record ItemOrderRequest(
        @Schema(description = "화면이 보관한 version", example = "3") @NotNull @PositiveOrZero Long expectedVersion,
        @Schema(description = "새 순서대로 늘어놓은 항목 번호", example = "[12, 10, 11]") @NotNull List<@NotNull Long> itemIds) {
}
