package com.ssafy.tastesync.model.dto.request;

import java.math.BigDecimal;
import java.time.LocalTime;

import com.fasterxml.jackson.annotation.JsonFormat;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/**
 * 일정 항목 수정. 모든 값을 바꾸므로(PUT) 비워 보낸 값은 지워진다.
 * dayId 가 없거나 지금 일차와 같으면 옮기지 않는다. 다른 일차면 그 일차의 마지막으로 옮긴다.
 * 비용은 1인 기준(원)이다. 길이·범위 제한은 trip_items 의 컬럼과 CHECK 제약에 맞춘다.
 */
public record ItemUpdateRequest(
        @Schema(description = "화면이 보관한 version", example = "0") @NotNull @PositiveOrZero Long expectedVersion,
        @Schema(description = "옮길 일차. 없으면 옮기지 않는다", example = "2") Long dayId,
        @Schema(description = "관광지 번호. 있으면 장소명·주소·좌표를 관광지 값으로 채운다. 없으면 직접 입력한 항목", example = "125266") Long attractionNo,
        @Schema(description = "카카오 장소 ID. 관광지 항목이면 보내지 않는다(C001)", example = "8155563") @Size(max = 20) String kakaoPlaceId,
        @Schema(description = "장소명. 직접 입력한 항목이면 필수, 관광지 항목이면 무시", example = "성산일출봉") @Size(max = 100) String placeName,
        @Schema(example = "제주특별자치도 서귀포시 성산읍 성산리 1") @Size(max = 200) String address,
        @Schema(example = "33.45806") @DecimalMin("-90") @DecimalMax("90") BigDecimal latitude,
        @Schema(example = "126.94250") @DecimalMin("-180") @DecimalMax("180") BigDecimal longitude,
        @Schema(type = "string", description = "방문 시각 HH:mm", example = "09:30")
        @JsonFormat(pattern = "HH:mm") LocalTime visitTime,
        @Schema(description = "체류 시간(분). 관광지 항목에서 비우면 관광지 기본값", example = "90") @Positive Integer stayMinutes,
        @Schema(description = "비용(원, 1인). 관광지 항목에서 비우면 관광지 추정 비용", example = "5000") @PositiveOrZero Integer cost,
        @Schema(description = "메모 (일행만 본다)", example = "일출 보려면 6시 반 출발") @Size(max = 500) String memo)
        implements ItemFields {
}
