package com.ssafy.tastesync.model.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;

/**
 * AI 대안 생성 요청. 본문 전체가 선택이다. 출발지가 없으면 서버가 지역 두 곳을 정한다.
 *
 * @param start 출발지. 있으면 그 근처(반경 7~10km)에서 후보를 고르고, 첫 장소까지 이동 시간도 정한다
 */
public record AiPlanCreateRequest(
        @Schema(description = "출발지 (선택). 없으면 지역을 서버가 정한다") @Valid AiPlanStart start) {
}
