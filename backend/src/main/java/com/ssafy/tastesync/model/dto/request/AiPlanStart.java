package com.ssafy.tastesync.model.dto.request;

import java.math.BigDecimal;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * AI 대안의 출발지 (숙소 등). 대안을 받을 때는 저장하지 않고, 확정할 때 보내면 그날 첫 항목으로 저장한다. 값이 빠지거나 범위를 벗어나면 C001.
 *
 * @param name      화면에 고른 장소 이름. AI 에는 추천 이유 문장용으로만 보낸다
 * @param latitude  위도
 * @param longitude 경도
 */
public record AiPlanStart(
        @Schema(example = "애월 숙소") @NotBlank @Size(max = 50) String name,
        @Schema(example = "33.4627") @NotNull @DecimalMin("-90") @DecimalMax("90") BigDecimal latitude,
        @Schema(example = "126.3093") @NotNull @DecimalMin("-180") @DecimalMax("180") BigDecimal longitude) {
}
