package com.ssafy.tastesync.model.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/**
 * 여행 정보 수정. 제목과 예산만 바꾼다. 기간과 지역은 바꿀 수 없다.
 * budget 을 null 로 보내면 예산을 지운다.
 */
public record TripUpdateRequest(
        @Schema(example = "제주 겨울 여행") @NotBlank @Size(max = 50) String title,
        @Schema(description = "예산(원). null 이면 지운다", example = "600000") @PositiveOrZero Integer budget,
        @Schema(description = "화면이 보관한 version", example = "0") @NotNull @PositiveOrZero Long expectedVersion) {
}
