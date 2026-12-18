package com.ssafy.tastesync.model.dto.request;

import java.time.LocalTime;

import com.fasterxml.jackson.annotation.JsonFormat;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/**
 * 확정할 대안의 항목 하나 (설계 그림 3-22). 관광지 번호, 방문 시각, 체류 시간만 받는다.
 * 장소명·주소·좌표·비용은 화면 값을 믿지 않고 DB 에서 다시 채운다 (명세 F11 3번).
 */
public record PlanApplyItem(
        @Schema(description = "관광지 번호 (대안 항목의 attractionNo)", example = "125266") @NotNull Long attractionNo,
        @Schema(type = "string", description = "방문 시각 HH:mm", example = "09:30")
        @NotNull @JsonFormat(pattern = "HH:mm") LocalTime visitTime,
        @Schema(description = "체류 시간(분)", example = "90") @NotNull @Positive Integer stayMinutes) {
}
