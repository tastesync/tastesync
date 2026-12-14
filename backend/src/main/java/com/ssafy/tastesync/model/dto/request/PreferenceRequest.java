package com.ssafy.tastesync.model.dto.request;

import java.util.List;

import com.ssafy.tastesync.model.dto.enums.InterestTag;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 내 관심 분야 저장 (설계 그림 3-20). 1~3개만 받는다. 목록에 없는 태그거나 4개 이상이면 C001 이다.
 * 목록에 없는 태그는 JSON 을 읽을 때 실패해 C001 이 된다.
 */
public record PreferenceRequest(
        @Schema(description = "InterestTag 1~3개", example = "[\"SEA\", \"CAFE\"]")
        @NotNull @Size(min = 1, max = 3) List<@NotNull InterestTag> interestTags) {
}
