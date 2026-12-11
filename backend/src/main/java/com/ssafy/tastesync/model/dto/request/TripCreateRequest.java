package com.ssafy.tastesync.model.dto.request;

import java.time.LocalDate;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/**
 * 여행 생성. 기간 검사(시작일 > 종료일이면 T004, 최대 일수를 넘으면 C001)는 서비스가 한다.
 * 만든 회원은 토큰에서 꺼내 방장으로 등록한다.
 */
public record TripCreateRequest(
        @Schema(example = "제주 겨울 여행") @NotBlank @Size(max = 50) String title,
        @Schema(example = "2026-12-24") @NotNull LocalDate startDate,
        @Schema(example = "2026-12-26") @NotNull LocalDate endDate,
        @Schema(example = "39") @NotNull Integer sidoCode,
        @Schema(description = "예산(원). 없으면 null", example = "500000") @PositiveOrZero Integer budget) {
}
