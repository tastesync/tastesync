package com.ssafy.tastesync.model.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;

/**
 * 게시글 목록 조건 (쿼리 파라미터, 설계 그림 3-14). 페이지 기본값과 상한은 서비스가 정한다.
 * page·size 는 설계 그림의 int 대신 Integer 다. 쿼리에 없을 때 C001 이 되지 않게 한다. (AttractionSearchRequest 와 같다)
 */
public record PostSearchRequest(
        @Schema(description = "제목 키워드", example = "제주") @Size(max = 100) String keyword,
        @Schema(description = "페이지. 1부터. 없거나 1보다 작으면 1", example = "1") Integer page,
        @Schema(description = "페이지 크기. 최대 50 (넘으면 50). 없거나 1보다 작으면 10", example = "10") Integer size) {
}
