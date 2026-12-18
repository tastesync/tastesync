package com.ssafy.tastesync.model.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

/**
 * 관광지 동기화 실행 요청 (설계 그림 3-18).
 *
 * @param sidoCode 동기화할 시도. 없는 코드면 G002
 * @param fullSync true 면 마지막 성공 시각과 관계없이 처음부터 받는다. 빠지면 false.
 *                 그림 3-18 은 boolean 이지만 Jackson 3 는 빠진 기본형을 오류(C001)로 보므로 Boolean 으로 받는다
 */
public record AttractionSyncRequest(
        @Schema(description = "시도 코드", example = "39") @NotNull Integer sidoCode,
        @Schema(description = "전체 동기화 여부", example = "false") Boolean fullSync) {

    public boolean isFullSync() {
        return Boolean.TRUE.equals(fullSync);
    }
}
